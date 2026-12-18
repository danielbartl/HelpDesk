package dev.sivalabs.helpdesk.assistant.boundary;

import dev.sivalabs.helpdesk.assistant.control.HelpAssistant;
import dev.sivalabs.helpdesk.assistant.entity.Conversation;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The assistant page's entry point. Questions are answered in the background, outside any transaction; a draft's
 * ticket is created in its own.
 */
@Component
public class Assistant {
    private final HelpAssistant assistant;

    Assistant(HelpAssistant assistant) {
        this.assistant = assistant;
    }

    public boolean canCreateTickets(@Nullable Object principal) {
        return assistant.canCreateTickets(principal);
    }

    /**
     * Adds the question to the conversation and answers it in the background, as the signed-in user. A blank or
     * overlong question is rejected with a {@link jakarta.validation.ConstraintViolationException}.
     */
    public void ask(Conversation conversation, String question, Object principal) {
        assistant.ask(conversation, question, principal);
    }

    /**
     * Creates the ticket of a draft proposed in the conversation, raised by the user, once.
     *
     * @throws dev.sivalabs.helpdesk.assistant.control.DraftNotFoundException when the draft is not one of the
     *     conversation
     */
    @Transactional
    public void createTicket(Conversation conversation, String draftId, Object principal) {
        assistant.createTicket(conversation, draftId, principal);
    }
}
