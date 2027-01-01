package dev.sivalabs.helpdesk.assistant.control;

import dev.sivalabs.helpdesk.assistant.entity.ChatTurn;
import dev.sivalabs.helpdesk.assistant.entity.Conversation;
import dev.sivalabs.helpdesk.assistant.entity.PendingReply;
import dev.sivalabs.helpdesk.assistant.entity.TicketDraft;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.knowledgebase.control.KnowledgeBase;
import dev.sivalabs.helpdesk.knowledgebase.entity.KnowledgeSnippet;
import dev.sivalabs.helpdesk.tickets.control.InactiveCategoryException;
import dev.sivalabs.helpdesk.tickets.control.TicketDesk;
import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.concurrent.DelegatingSecurityContextRunnable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.validation.annotation.Validated;

/**
 * Answers questions from the community knowledge base: finds the sections closest to the question and asks the chat
 * model to answer from them only, with the recent conversation for follow-up questions. Can raise tickets too.
 */
@Component
@Validated
public class HelpAssistant {
    private static final Logger LOG = LoggerFactory.getLogger(HelpAssistant.class);

    /** The longest question the assistant takes (R1.5). */
    public static final int MAX_QUESTION_LENGTH = 2000;

    static final int CONTEXT_SECTIONS = 4;
    static final int HISTORY_TURNS = 10;

    static final String SYSTEM_PROMPT = """
            You are the HelpDesk assistant of a gated residential community. You help residents, staff and
            administrators with questions about the community's rules, amenities, maintenance and emergencies.

            Answer questions about the community only from the CONTEXT below, which comes from the community's
            documents. If the context does not contain the answer, say that you do not know and suggest contacting the
            association office. Never invent rules, timings, fees or phone numbers.
            Keep answers short and practical. Use plain text without Markdown.

            %s

            CONTEXT:
            %s
            """;

    static final String CAN_CREATE_TICKETS = """
            You can also prepare maintenance tickets for the signed-in user.
            When the user reports a problem that needs fixing:
            - Work out a short title and a description that says what is wrong and where (block, flat, floor). Ask
              for anything important that is missing.
            - Pick the best matching category from listCategories, and a priority: LOW, MEDIUM, HIGH, or CRITICAL
              only for emergencies such as flooding, fire risk, a power failure or someone stuck in a lift.
            - Call proposeTicket once per problem. The user sees the draft and creates the ticket with the Create
              ticket button. Never say that a ticket has been created.""";

    static final String CANNOT_CREATE_TICKETS = """
            You cannot raise tickets for this user. If they report a problem, tell them that residents and
            administrators raise tickets.""";

    static final String UNAVAILABLE =
            "Sorry, I can't answer right now because the AI service is not available. Please try again later.";

    private final ChatClient chatClient;
    private final KnowledgeBase knowledgeBase;
    private final TicketDesk ticketDesk;
    private final CategoryCatalog categoryCatalog;
    private final AccessPolicy accessPolicy;
    private final TaskExecutor executor;

    HelpAssistant(
            ChatClient.Builder chatClientBuilder,
            KnowledgeBase knowledgeBase,
            TicketDesk ticketDesk,
            CategoryCatalog categoryCatalog,
            AccessPolicy accessPolicy,
            @Qualifier("applicationTaskExecutor") TaskExecutor executor) {
        this.chatClient = chatClientBuilder.build();
        this.knowledgeBase = knowledgeBase;
        this.ticketDesk = ticketDesk;
        this.categoryCatalog = categoryCatalog;
        this.accessPolicy = accessPolicy;
        this.executor = executor;
    }

    public boolean canCreateTickets(@Nullable Object principal) {
        return accessPolicy.canCreateTicket(principal) && principal instanceof SecurityUser;
    }

    /**
     * Adds the question to the conversation and answers it in the background, as the signed-in user: the answer, or
     * an apology when the model fails, joins the conversation when it is ready. A blank or overlong question is
     * rejected with a {@link jakarta.validation.ConstraintViolationException} and never reaches the model.
     */
    public void ask(
            Conversation conversation,
            @NotBlank(message = "Type a question")
                    @Size(
                            max = MAX_QUESTION_LENGTH,
                            message = "Questions must be at most " + MAX_QUESTION_LENGTH + " characters")
                    String question,
            Object principal) {
        var pending = conversation.ask(question);
        executor.execute(
                new DelegatingSecurityContextRunnable(() -> conversation.answer(pending, answer(pending, principal))));
    }

    /**
     * The answer to a question; for users who may create tickets, the model is also given {@link TicketTools} to
     * propose tickets.
     */
    private ChatTurn answer(PendingReply question, Object principal) {
        try {
            var snippets = knowledgeBase.search(question.question(), CONTEXT_SECTIONS);
            var tools = canCreateTickets(principal) ? new TicketTools(categoryCatalog) : null;
            var prompt = chatClient
                    .prompt()
                    .system(SYSTEM_PROMPT.formatted(
                            tools == null ? CANNOT_CREATE_TICKETS : CAN_CREATE_TICKETS, context(snippets)))
                    .messages(historyMessages(question.history()))
                    .user(question.question());
            if (tools != null) {
                prompt = prompt.tools(tools);
            }
            var answer = prompt.call().content();
            var sources = snippets.stream()
                    .map(s -> s.documentTitle() + " - " + s.section())
                    .distinct()
                    .toList();
            LOG.info("Assistant answered a question using {} knowledge base sections", snippets.size());
            var drafts = tools == null ? List.<TicketDraft>of() : tools.drafts();
            return ChatTurn.answer(answer == null ? "" : answer.strip(), sources, drafts);
        } catch (RuntimeException e) {
            LOG.error("Assistant failed to answer", e);
            return ChatTurn.failure(UNAVAILABLE);
        }
    }

    /**
     * Creates the ticket of a draft proposed in the conversation, raised by the user and assigned as from the New
     * Ticket page, and says so in the conversation once the caller's transaction commits; a draft's ticket is created
     * once, also when two requests ask for it at the same time.
     *
     * @throws DraftNotFoundException when the draft is not one of the conversation
     */
    public void createTicket(Conversation conversation, String draftId, Object principal) {
        if (!canCreateTickets(principal)) {
            throw new AccessDeniedException("You cannot create tickets");
        }
        var draft = conversation.findDraft(draftId).orElseThrow(() -> new DraftNotFoundException("Draft not found"));
        if (!conversation.startCreating(draftId)) {
            return;
        }
        var userId = ((SecurityUser) principal).getId();
        try {
            var id = ticketDesk.createTicket(
                    draft.title(), draft.description(), draft.priority(), draft.categoryId(), userId);
            LOG.info("Ticket #{} created from an assistant draft by user {}", id, userId);
            // The claim lasts until the ticket is stored or rolled back: only then is it known whether there is one.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED) {
                        conversation.created(draft, id);
                    }
                    conversation.stopCreating(draftId);
                }
            });
        } catch (InactiveCategoryException e) {
            conversation.stopCreating(draftId);
            LOG.warn("Ticket from an assistant draft not created: {}", e.getMessage());
            conversation.add(ChatTurn.failure("The ticket was not created: its category is no longer active."
                    + " Describe the problem again and I will prepare a new draft."));
        } catch (RuntimeException e) {
            conversation.stopCreating(draftId);
            throw e;
        }
    }

    private static String context(List<KnowledgeSnippet> snippets) {
        if (snippets.isEmpty()) {
            return "(no matching documents)";
        }
        return snippets.stream().map(KnowledgeSnippet::text).collect(Collectors.joining("\n\n---\n\n"));
    }

    /** The last turns before the question, without failed answers. */
    private static List<Message> historyMessages(List<ChatTurn> history) {
        var usable = history.stream().filter(t -> !t.error()).toList();
        var recent = usable.subList(Math.max(0, usable.size() - HISTORY_TURNS), usable.size());
        var messages = new ArrayList<Message>();
        for (var turn : recent) {
            messages.add(turn.isUser() ? new UserMessage(turn.text()) : new AssistantMessage(turn.text()));
        }
        return messages;
    }
}
