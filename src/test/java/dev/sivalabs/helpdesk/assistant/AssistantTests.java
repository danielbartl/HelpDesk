package dev.sivalabs.helpdesk.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.FakeChatModel;
import dev.sivalabs.helpdesk.assistant.boundary.Assistant;
import dev.sivalabs.helpdesk.assistant.control.DraftNotFoundException;
import dev.sivalabs.helpdesk.assistant.entity.ChatTurn;
import dev.sivalabs.helpdesk.assistant.entity.Conversation;
import dev.sivalabs.helpdesk.assistant.entity.TicketDraft;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The assistant component's requirements (see its {@code package-info.java}), one or more tests each; what the page shows
 * of them is in {@link AssistantPageTests}.
 *
 * <p>Every test starts with the seeded categories, all active, and the knowledge base loaded from the community's
 * documents; a resident, Priya, and a staff member, Ravi; no tickets; and a new conversation. The chat model answers
 * "Test answer to: " and the question, unless the test's given says otherwise.
 */
@Sql("/test-data.sql")
class AssistantTests extends BaseIT {
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);
    static final long PLUMBING = 1L;
    static final long GARDENING = 7L;

    static final String KITCHEN_SINK = """
            {"title": "Kitchen sink leaking", "description": "Water drips under the sink in A-101.",
             "priority": "high", "categoryId": 1}""";

    @Autowired
    Assistant assistant;

    @Autowired
    FakeChatModel chatModel;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    Conversation conversation = new Conversation();

    @BeforeEach
    void addPriyaAndRavi() {
        tx.executeWithoutResult(s -> jdbcTemplate.update("""
                insert into users(id, email, password, name, role) values
                (900, 'priya@example.com', 'x', 'Priya Nair', 'ROLE_USER'),
                (901, 'ravi@example.com', 'x', 'Ravi Kumar', 'ROLE_STAFF')
                """));
    }

    @AfterEach
    void resetTheModel() {
        chatModel.reset();
        TestSecurityContextHolder.clearContext();
    }

    // R1: Answers from the knowledge base

    @Test
    @DisplayName("R1.1 — answers from the closest knowledge base sections and lists them as sources")
    void givenThePoolTimings_whenPriyaAsksWhenThePoolIsOpen_thenTheAnswerDrawsOnTheSwimmingPoolSection() {
        // given
        chatModel.answerWith(prompt -> FakeChatModel.text("The pool is open from 6 AM to 9 AM and 4 PM to 8 PM."));

        // when
        var answer = ask(PRIYA, "When is the swimming pool open?");

        // then
        assertThat(answer.text()).isEqualTo("The pool is open from 6 AM to 9 AM and 4 PM to 8 PM.");
        assertThat(answer.sources()).contains("Amenities - Swimming pool").hasSizeLessThanOrEqualTo(4);
        assertThat(systemPrompt()).contains("6 AM to 9 AM");
    }

    @Test
    @DisplayName("R1.2 — tells the model to answer only from the sections, or say it does not know")
    void givenAnyQuestion_whenPriyaAsksIt_thenTheModelIsToldToAnswerOnlyFromTheContext() {
        // given
        var question = "Can I park a second car?";

        // when
        ask(PRIYA, question);

        // then
        assertThat(systemPrompt())
                .contains("Answer questions about the community only from the CONTEXT")
                .contains("If the context does not contain the answer, say that you do not know");
    }

    @Test
    @DisplayName("R1.3 — gives the model the earlier turns for a follow-up question")
    void givenPriyaAskedAboutDogs_whenSheAsksAFollowUp_thenTheModelGetsTheEarlierQuestionAndAnswer() {
        // given
        ask(PRIYA, "Can I keep a dog?");

        // when
        ask(PRIYA, "Is it allowed in the gym?");

        // then
        assertThat(messagesSent())
                .containsExactly(
                        "SYSTEM",
                        "USER: Can I keep a dog?",
                        "ASSISTANT: Test answer to: Can I keep a dog?",
                        "USER: Is it allowed in the gym?");
    }

    @Test
    @DisplayName("R1.3 — gives the model the last 10 turns before the question")
    void givenSixQuestionsAnswered_whenPriyaAsksASeventh_thenTheModelGetsOnlyTheLastTenTurns() {
        // given
        for (int i = 1; i <= 6; i++) {
            ask(PRIYA, "Question " + i);
        }

        // when
        ask(PRIYA, "Question 7");

        // then
        assertThat(messagesSent())
                .containsExactly(
                        "SYSTEM",
                        "USER: Question 2",
                        "ASSISTANT: Test answer to: Question 2",
                        "USER: Question 3",
                        "ASSISTANT: Test answer to: Question 3",
                        "USER: Question 4",
                        "ASSISTANT: Test answer to: Question 4",
                        "USER: Question 5",
                        "ASSISTANT: Test answer to: Question 5",
                        "USER: Question 6",
                        "ASSISTANT: Test answer to: Question 6",
                        "USER: Question 7");
    }

    @Test
    @DisplayName("R1.3 — leaves failed answers out of the turns given to the model")
    void givenAQuestionTheModelFailedToAnswer_whenPriyaAsksAgain_thenTheApologyIsLeftOut() {
        // given
        chatModel.failWith(new IllegalStateException("Connection refused"));
        ask(PRIYA, "When is the gym open?");
        chatModel.reset();

        // when
        ask(PRIYA, "When is the gym open, please?");

        // then
        assertThat(messagesSent())
                .containsExactly("SYSTEM", "USER: When is the gym open?", "USER: When is the gym open, please?");
    }

    @Test
    @DisplayName("R1.4 — apologises, as an error, when the model is unavailable")
    void givenTheModelCannotBeReached_whenPriyaAsks_thenSheGetsAnApologyMarkedAsAnError() {
        // given
        chatModel.failWith(new IllegalStateException("Connection refused"));

        // when
        var answer = ask(PRIYA, "When is the gym open?");

        // then
        assertThat(answer.text()).contains("the AI service is not available");
        assertThat(answer.error()).isTrue();
    }

    @ParameterizedTest
    @MethodSource("badQuestions")
    @DisplayName("R1.5 — rejects a blank or overlong question and does not ask the model")
    void givenABadQuestion_whenPriyaAsksIt_thenItIsRejectedAndTheModelIsNotAsked(String question, String reason) {
        // given
        signInAs(PRIYA);

        // when / then
        assertThatThrownBy(() -> assistant.ask(conversation, question, PRIYA))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining(reason);
        assertThat(conversation.turns()).isEmpty();
        assertThat(chatModel.lastPrompt()).isNull();
    }

    static Stream<Arguments> badQuestions() {
        return Stream.of(
                Arguments.of("", "Type a question"),
                Arguments.of("   ", "Type a question"),
                Arguments.of("x".repeat(2001), "Questions must be at most 2000 characters"));
    }

    // R2: The conversation

    @Test
    @DisplayName("R2.2 — keeps the most recent 40 turns")
    void givenTwentyQuestionsAnswered_whenPriyaAsksATwentyFirst_thenTheFirstQuestionAndAnswerAreDropped() {
        // given
        for (int i = 1; i <= 20; i++) {
            ask(PRIYA, "Question " + i);
        }

        // when
        ask(PRIYA, "Question 21");

        // then
        var turns = conversation.turns();
        assertThat(turns).hasSize(40);
        assertThat(turns.getFirst().text()).isEqualTo("Question 2");
        assertThat(turns.getLast().text()).isEqualTo("Test answer to: Question 21");
    }

    @Test
    @DisplayName("R2.4 — sends anyone not signed in to sign in")
    void givenNobodyIsSignedIn_whenTheAssistantIsOpened_thenTheyAreSentToSignIn() {
        // given
        var path = "/assistant";

        // when
        var response = mvc.get().uri(path);

        // then
        assertThat(response).hasStatus3xxRedirection().hasRedirectedUrl("/login");
    }

    // R3: Tickets through the conversation

    @Test
    @DisplayName("R3.1 — gives a resident the ticket tools and forbids saying a ticket was created")
    void givenPriyaIsAResident_whenSheReportsAProblem_thenTheModelMayListCategoriesAndProposeATicket() {
        // given
        var problem = "My kitchen sink is leaking.";

        // when
        ask(PRIYA, problem);

        // then
        assertThat(chatModel.lastToolNames()).containsExactlyInAnyOrder("listCategories", "proposeTicket");
        assertThat(systemPrompt()).contains("Never say that a ticket has been created");
    }

    @Test
    @DisplayName("R3.1 — lists only the active categories to the model")
    void givenGardeningIsDeactivated_whenTheModelListsTheCategories_thenGardeningIsNotAmongThem() {
        // given
        deactivate(GARDENING);
        chatModel.answerWith(callingThenReporting("listCategories", "{}"));

        // when
        ask(PRIYA, "My garden needs trimming.");

        // then
        assertThat(lastToolResult())
                .contains("Plumbing")
                .contains("Lift Maintenance")
                .doesNotContain("Gardening");
    }

    @Test
    @DisplayName("R3.2 — gives staff no ticket tools and tells the model so")
    void givenRaviIsStaff_whenHeReportsAProblem_thenTheModelGetsNoToolsAndKnowsItCannotRaiseTickets() {
        // given
        var problem = "The lift is broken.";

        // when
        ask(RAVI, problem);

        // then
        assertThat(chatModel.lastToolNames()).isEmpty();
        assertThat(systemPrompt()).contains("You cannot raise tickets for this user");
    }

    @Test
    @DisplayName("R3.3 — shows a proposed ticket as a draft and creates nothing")
    void givenTheModelProposesATicket_whenPriyaReportsTheLeak_thenTheAnswerCarriesTheDraftAndNoTicketExists() {
        // given
        chatModel.answerWith(callingThenReporting("proposeTicket", KITCHEN_SINK));

        // when
        var answer = ask(PRIYA, "My kitchen sink is leaking in A-101.");

        // then
        assertThat(answer.drafts())
                .singleElement()
                .returns("Kitchen sink leaking", TicketDraft::title)
                .returns("Water drips under the sink in A-101.", TicketDraft::description)
                .returns(TicketPriority.HIGH, TicketDraft::priority)
                .returns("Plumbing", TicketDraft::categoryName);
        assertThat(lastToolResult()).contains("NOT created yet");
        assertThat(ticketCount()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badProposals")
    @DisplayName("R3.4 — does not propose a bad ticket and tells the model what to fix")
    void givenABadProposal_whenTheModelProposesIt_thenNoDraftIsShownAndTheModelIsToldWhy(
            String what, String arguments, String why) {
        // given
        deactivate(GARDENING);
        chatModel.answerWith(callingThenReporting("proposeTicket", arguments));

        // when
        var answer = ask(PRIYA, "Raise it.");

        // then
        assertThat(answer.drafts()).isEmpty();
        assertThat(lastToolResult()).contains(why);
    }

    static Stream<Arguments> badProposals() {
        return Stream.of(
                Arguments.of(
                        "no title",
                        proposal(" ", "Stuck.", "HIGH", 6),
                        "the title is required and must be at most 200 characters"),
                Arguments.of(
                        "a title over 200 characters",
                        proposal("x".repeat(201), "Stuck.", "HIGH", 6),
                        "the title is required and must be at most 200 characters"),
                Arguments.of(
                        "no description",
                        proposal("Lift", "", "HIGH", 6),
                        "the description is required and must be at most 5000 characters"),
                Arguments.of(
                        "a description over 5000 characters",
                        proposal("Lift", "x".repeat(5001), "HIGH", 6),
                        "the description is required and must be at most 5000 characters"),
                Arguments.of(
                        "an unknown priority",
                        proposal("Lift", "Stuck.", "URGENT", 6),
                        "the priority must be one of LOW, MEDIUM, HIGH, CRITICAL"),
                Arguments.of(
                        "a deactivated category",
                        proposal("Hedge", "Overgrown.", "LOW", GARDENING),
                        "7 is not an active category id"));
    }

    @Test
    @DisplayName("R3.5 — creates a drafted ticket as raised by the user and says so")
    void givenADraftForTheLeak_whenPriyaCreatesIt_thenTheTicketIsRaisedByHerAndTheConversationSaysSo() {
        // given
        var draft = draftedLeak();

        // when
        createTicket(PRIYA, draft.id());

        // then
        var ticket = jdbcTemplate.queryForMap("select * from tickets");
        assertThat(ticket)
                .containsEntry("title", "Kitchen sink leaking")
                .containsEntry("description", "Water drips under the sink in A-101.")
                .containsEntry("priority", "HIGH")
                .containsEntry("category_id", PLUMBING)
                .containsEntry("created_by", PRIYA.getId())
                .containsEntry("status", "OPEN");
        var id = (Long) ticket.get("id");
        assertThat(conversation.createdTickets()).isEqualTo(Map.of(draft.id(), id));
        assertThat(conversation.turns().getLast().text())
                .startsWith("Ticket #" + id + " \"Kitchen sink leaking\" has been created.");
    }

    @Test
    @DisplayName("R3.6 — creates a draft's ticket once")
    void givenPriyaCreatedTheDraftsTicket_whenSheCreatesItAgain_thenThereIsStillOneTicket() {
        // given
        var draft = draftedLeak();
        createTicket(PRIYA, draft.id());

        // when
        createTicket(PRIYA, draft.id());

        // then
        assertThat(ticketCount()).isOne();
    }

    @Test
    @DisplayName("R3.6 — creates a draft's ticket once when two requests ask for it at the same time")
    void givenADraftForTheLeak_whenPriyaCreatesItTwiceAtTheSameTime_thenThereIsOneTicket() throws Exception {
        // given
        var draft = draftedLeak();

        // when
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Runnable create = () -> assistant.createTicket(conversation, draft.id(), PRIYA);
            // a creation reads the categories: locking them holds both requests up until both are under way
            var requests = tx.execute(s -> {
                jdbcTemplate.execute("lock table categories in access exclusive mode");
                var sent = List.<Future<?>>of(executor.submit(create), executor.submit(create));
                await().until(() -> sent.stream().filter(Future::isDone).count() + waitingForTheCategories() == 2);
                return sent;
            });
            for (var request : requests) {
                request.get();
            }
        }

        // then
        assertThat(ticketCount()).isOne();
        assertThat(conversation.createdTickets()).containsOnlyKeys(draft.id());
    }

    @Test
    @DisplayName("R3.7 — refuses a draft that is not one of the conversation")
    void givenADraftOfAnotherConversation_whenPriyaCreatesIt_thenItIsNotFound() {
        // given
        var elsewhere = "00000000-0000-0000-0000-000000000000";

        // when / then
        assertThatThrownBy(() -> createTicket(PRIYA, elsewhere)).isInstanceOf(DraftNotFoundException.class);
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R3.8 — does not create a draft's ticket once its category is deactivated")
    void givenPlumbingWasDeactivatedAfterTheDraft_whenPriyaCreatesIt_thenNoTicketIsCreatedAndTheConversationSaysWhy() {
        // given
        var draft = draftedLeak();
        deactivate(PLUMBING);

        // when
        createTicket(PRIYA, draft.id());

        // then
        assertThat(ticketCount()).isZero();
        var last = conversation.turns().getLast();
        assertThat(last.text()).contains("its category is no longer active");
        assertThat(last.error()).isTrue();
    }

    @Test
    @DisplayName("R3.9 — refuses staff a ticket from a draft")
    void givenADraftInTheConversation_whenRaviCreatesIt_thenHeIsRefused() {
        // given
        var draft = draftedLeak();

        // when / then
        assertThatThrownBy(() -> createTicket(RAVI, draft.id())).isInstanceOf(AccessDeniedException.class);
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R3.10 — says nothing of a ticket that was not stored, and creates it when asked again")
    void givenCreatingTheDraftsTicketWasRolledBack_whenPriyaCreatesItAgain_thenTheTicketIsCreated() {
        // given
        var draft = draftedLeak();
        var turnsBefore = conversation.turns();
        tx.executeWithoutResult(transaction -> {
            createTicket(PRIYA, draft.id());
            transaction.setRollbackOnly();
        });
        assertThat(conversation.createdTickets()).isEmpty();
        assertThat(conversation.turns()).isEqualTo(turnsBefore);

        // when
        createTicket(PRIYA, draft.id());

        // then
        assertThat(ticketCount()).isOne();
        assertThat(conversation.createdTickets()).containsOnlyKeys(draft.id());
    }

    /** Asks as the user, signed in, and waits for the answer, which is the conversation's last turn then. */
    ChatTurn ask(SecurityUser who, String question) {
        signInAs(who);
        assistant.ask(conversation, question, who);
        await().until(() -> !conversation.isAnswering());
        return conversation.turns().getLast();
    }

    /** Creates the draft's ticket as the user, signed in, as the page does. */
    void createTicket(SecurityUser who, String draftId) {
        signInAs(who);
        assistant.createTicket(conversation, draftId, who);
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    TicketDraft draftedLeak() {
        chatModel.answerWith(callingThenReporting("proposeTicket", KITCHEN_SINK));
        var answer = ask(PRIYA, "My kitchen sink is leaking in A-101.");
        chatModel.reset();
        return answer.drafts().getFirst();
    }

    /** A model that calls the tool first and then reports the tool's result, as real models do. */
    static Function<Prompt, ChatResponse> callingThenReporting(String tool, String arguments) {
        return prompt -> {
            var result = FakeChatModel.lastToolResult(prompt);
            return result == null ? FakeChatModel.toolCall(tool, arguments) : FakeChatModel.text("Done. " + result);
        };
    }

    static String proposal(String title, String description, String priority, long categoryId) {
        return """
                {"title": "%s", "description": "%s", "priority": "%s", "categoryId": %d}""".formatted(title, description, priority, categoryId);
    }

    String systemPrompt() {
        return chatModel.lastPrompt().getSystemMessage().getText();
    }

    /** The messages the model got, as "TYPE: text", the system message as "SYSTEM". */
    List<String> messagesSent() {
        return chatModel.lastPrompt().getInstructions().stream()
                .map(AssistantTests::describe)
                .toList();
    }

    static String describe(Message message) {
        return message.getMessageType() == MessageType.SYSTEM
                ? "SYSTEM"
                : message.getMessageType() + ": " + message.getText();
    }

    String lastToolResult() {
        return FakeChatModel.lastToolResult(chatModel.lastPrompt());
    }

    void deactivate(long categoryId) {
        tx.executeWithoutResult(
                s -> jdbcTemplate.update("update categories set active = false where id = ?", categoryId));
    }

    /** How many transactions wait for the locked categories. */
    long waitingForTheCategories() {
        return jdbcTemplate.queryForObject(
                "select count(*) from pg_locks where relation = 'categories'::regclass and not granted", Long.class);
    }

    long ticketCount() {
        return jdbcTemplate.queryForObject("select count(*) from tickets", Long.class);
    }
}
