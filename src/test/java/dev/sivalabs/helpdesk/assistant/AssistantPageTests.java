package dev.sivalabs.helpdesk.assistant;

import static dev.jbaby.wicket.testkit.locator.Locator.byLabel;
import static org.apache.wicket.feedback.FeedbackMessage.ERROR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.jbaby.wicket.testkit.WicketTestkit;
import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.BrowserLikeWicketTester;
import dev.sivalabs.helpdesk.FakeChatModel;
import dev.sivalabs.helpdesk.assistant.boundary.AssistantPage;
import dev.sivalabs.helpdesk.assistant.entity.Conversation;
import dev.sivalabs.helpdesk.users.Role;
import dev.sivalabs.helpdesk.users.SecurityUser;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.wicket.markup.html.link.AbstractLink;
import org.apache.wicket.util.tester.WicketTester;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The assistant page as residents and staff use it, in the whole application: what the conversation shows and what
 * sending a question or creating a drafted ticket does. The rules behind them are the requirements in
 * {@link AssistantTests}.
 *
 * <p>Every test starts with the seeded categories and the knowledge base; a resident, Priya, and a staff member, Ravi;
 * no tickets; and no conversation. The chat model answers "Test answer to: " and the question, unless the test's given
 * says otherwise.
 */
@Sql("/test-data.sql")
class AssistantPageTests extends BaseIT {
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);

    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    FakeChatModel chatModel;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    WicketTester tester;
    WicketTestkit page;
    CountDownLatch modelMayAnswer = new CountDownLatch(0);

    @BeforeEach
    void openABrowser() {
        tx.executeWithoutResult(s -> jdbcTemplate.update("""
                insert into users(id, email, password, name, role) values
                (900, 'priya@example.com', 'x', 'Priya Nair', 'ROLE_USER'),
                (901, 'ravi@example.com', 'x', 'Ravi Kumar', 'ROLE_STAFF')
                """));
        tester = new BrowserLikeWicketTester(applicationContext);
        page = WicketTestkit.of(tester);
    }

    @AfterEach
    void closeTheBrowser() {
        modelMayAnswer.countDown();
        await().until(() -> !conversation().isAnswering());
        chatModel.reset();
        tester.destroy();
        TestSecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("R1.1 — shows the sections an answer drew on")
    void givenPriyaAsksWhenThePoolIsOpen_whenTheAnswerArrives_thenItListsTheSwimmingPoolSectionAsASource() {
        // given
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("When is the swimming pool open?");

        // when
        showTheAnswer();

        // then
        tester.assertContains("Test answer to: When is the swimming pool open?");
        tester.assertContains("Sources:");
        tester.assertContains("Amenities - Swimming pool");
    }

    @Test
    @DisplayName("R1.4 — shows the apology as an error")
    void givenTheModelCannotBeReached_whenPriyasAnswerArrives_thenItIsAnErrorThatSaysTheServiceIsNotAvailable() {
        // given
        chatModel.failWith(new IllegalStateException("Connection refused"));
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("When is the gym open?");

        // when
        showTheAnswer();

        // then
        tester.assertContains("Error: ");
        tester.assertContains("the AI service is not available");
    }

    @Test
    @DisplayName("R1.5 — rejects a blank question")
    void givenPriyaOnTheAssistant_whenSheSendsABlankQuestion_thenSheIsAskedToTypeOneAndNothingIsAsked() {
        // given
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);

        // when
        send("   ");

        // then
        page.assertFeedbackOn(byLabel("Your question"), ERROR, "Type a question");
        assertThat(conversation().turns()).isEmpty();
        assertThat(chatModel.lastPrompt()).isNull();
    }

    @Test
    @DisplayName("R1.5 — rejects a question longer than 2000 characters")
    void givenPriyaOnTheAssistant_whenSheSendsAQuestionOf2001Characters_thenSheIsToldTheLimitAndNothingIsAsked() {
        // given
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);

        // when
        send("x".repeat(2001));

        // then
        page.assertFeedbackOn(byLabel("Your question"), ERROR, "Questions must be at most 2000 characters");
        assertThat(conversation().turns()).isEmpty();
        assertThat(chatModel.lastPrompt()).isNull();
    }

    @Test
    @DisplayName("R2.1 — shows the question at once, with an answer being written")
    void givenTheModelIsStillAnswering_whenPriyaSendsAQuestion_thenTheQuestionShowsWithAnAnswerBeingWritten() {
        // given
        holdTheModelsAnswer();
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);

        // when
        send("When is the gym open?");

        // then
        tester.assertContains("When is the gym open?");
        tester.assertContains("Writing a reply");
        tester.assertContainsNot("Test answer to");
    }

    @Test
    @DisplayName("R2.1 — still shows an answer being written when the page is opened again")
    void givenPriyasQuestionIsStillBeingAnswered_whenSheOpensTheAssistantAgain_thenTheAnswerIsStillBeingWritten() {
        // given
        holdTheModelsAnswer();
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("When is the gym open?");

        // when
        tester.startPage(AssistantPage.class);

        // then
        tester.assertContains("When is the gym open?");
        tester.assertContains("Writing a reply");
    }

    @Test
    @DisplayName("R2.1 — shows the answer once it is there")
    void givenPriyasQuestionIsBeingAnswered_whenTheModelAnswers_thenTheAnswerTakesThePlaceOfTheOneBeingWritten() {
        // given
        holdTheModelsAnswer();
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("When is the gym open?");

        // when
        modelMayAnswer.countDown();
        showTheAnswer();

        // then
        tester.startPage(AssistantPage.class);
        tester.assertContains("Test answer to: When is the gym open?");
        tester.assertContainsNot("Writing a reply");
    }

    @Test
    @DisplayName("R2.5 — without JavaScript, offers a link in place of the answer being written")
    void givenTheModelIsStillAnswering_whenPriyaSendsAQuestion_thenALinkForBrowsersWithoutJavaScriptIsOffered() {
        // given
        holdTheModelsAnswer();
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);

        // when
        send("When is the gym open?");

        // then
        tester.assertContains("<noscript><a[^>]*>\\s*<span[^>]*>Load content</span>");
    }

    @Test
    @DisplayName("R2.5 — without JavaScript, the link shows the answer once it is there")
    void givenPriyasQuestionWasAnswered_whenSheFollowsTheLink_thenSheSeesTheAnswer() {
        // given
        holdTheModelsAnswer();
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("When is the gym open?");
        modelMayAnswer.countDown();
        await().until(() -> !conversation().isAnswering());

        // when
        tester.clickLink(linkForBrowsersWithoutJavaScript(), false);

        // then
        tester.assertContains("Test answer to: When is the gym open?");
        tester.assertContainsNot("Writing a reply");
    }

    @Test
    @DisplayName("R2.3 — forgets the conversation when the user starts a new one")
    void givenPriyaHasAConversation_whenSheStartsANewOne_thenTheAssistantAsksHowItCanHelp() {
        // given
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("When is the gym open?");
        showTheAnswer();
        tester.startPage(AssistantPage.class);

        // when
        page.form("newConversation").submit("clear");

        // then
        tester.assertContains("How can I help?");
        tester.assertContainsNot("When is the gym open?");
    }

    @Test
    @DisplayName("R2.4 — opens the assistant to every signed-in user")
    void givenRaviIsStaff_whenHeOpensTheAssistant_thenItIsShown() {
        // given
        signInAs(RAVI);

        // when
        tester.startPage(AssistantPage.class);

        // then
        tester.assertRenderedPage(AssistantPage.class);
        tester.assertContains("Ask the assistant");
    }

    @Test
    @DisplayName("R3.1 — invites a resident to describe a problem")
    void givenPriyaIsAResident_whenSheOpensTheAssistant_thenItOffersToDraftATicket() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(AssistantPage.class);

        // then
        tester.assertContains("How can I help?");
        tester.assertContains("Describe a problem and the assistant will draft a ticket for you to create.");
    }

    @Test
    @DisplayName("R3.2 — does not invite staff to describe a problem")
    void givenRaviIsStaff_whenHeOpensTheAssistant_thenItDoesNotOfferToDraftATicket() {
        // given
        signInAs(RAVI);

        // when
        tester.startPage(AssistantPage.class);

        // then
        tester.assertContains("How can I help?");
        tester.assertContainsNot("draft a ticket for you");
    }

    @Test
    @DisplayName("R3.3 — shows a proposed ticket as a draft to create")
    void givenTheModelProposesATicket_whenPriyasAnswerArrives_thenItShowsTheDraftWithACreateButton() {
        // given
        chatModel.answerWith(AssistantTests.callingThenReporting("proposeTicket", AssistantTests.KITCHEN_SINK));
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("My kitchen sink is leaking in A-101.");

        // when
        showTheAnswer();

        // then
        tester.startPage(AssistantPage.class);
        tester.assertContains("Draft ticket");
        tester.assertContains("Kitchen sink leaking");
        tester.assertContains("Plumbing");
        tester.assertContains("High");
        tester.assertContains("Water drips under the sink in A-101.");
        tester.assertContains("Create ticket");
    }

    @Test
    @DisplayName("R3.5 — links the draft to the ticket created from it")
    void givenADraftForTheLeak_whenPriyaCreatesTheTicket_thenTheDraftLinksToItAndTheConversationSaysSo() {
        // given
        chatModel.answerWith(AssistantTests.callingThenReporting("proposeTicket", AssistantTests.KITCHEN_SINK));
        signInAs(PRIYA);
        tester.startPage(AssistantPage.class);
        send("My kitchen sink is leaking in A-101.");
        showTheAnswer();
        tester.startPage(AssistantPage.class);

        // when
        page.form("createForm").submit("create");

        // then
        var id = jdbcTemplate.queryForObject("select id from tickets", Long.class);
        tester.assertContains("View ticket #" + id);
        tester.assertContains("href=\"./tickets/" + id + "\"");
        tester.assertContains("has been created. Open it from the draft above to follow its progress.");
        tester.assertContainsNot("Create ticket</button>");
    }

    void send(String question) {
        page.form("form").set(byLabel("Your question"), question).submit("send");
    }

    /** The path of the link a browser without JavaScript shows in place of the answer being written. */
    String linkForBrowsersWithoutJavaScript() {
        AbstractLink link = tester.getLastRenderedPage()
                .visitChildren(AbstractLink.class, (AbstractLink candidate, IVisit<AbstractLink> visit) -> {
                    if (candidate.getId().equals("load")) {
                        visit.stop(candidate);
                    }
                });
        return link.getPageRelativePath();
    }

    /** Waits for the model's answer, then lets the page check for it as the browser does. */
    void showTheAnswer() {
        await().until(() -> !conversation().isAnswering());
        tester.executeAllTimerBehaviors(tester.getLastRenderedPage());
    }

    /** The model answers only once the test lets it ({@link #modelMayAnswer}). */
    void holdTheModelsAnswer() {
        var latch = new CountDownLatch(1);
        modelMayAnswer = latch;
        chatModel.answerWith(prompt -> {
            try {
                latch.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return FakeChatModel.text(
                    "Test answer to: " + prompt.getUserMessage().getText());
        });
    }

    Conversation conversation() {
        return Conversation.of(tester.getHttpSession());
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
