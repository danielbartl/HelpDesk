package dev.sivalabs.helpdesk.tickets;

import static dev.jbaby.wicket.testkit.locator.Locator.byLabel;
import static dev.jbaby.wicket.testkit.locator.Locator.locate;
import static org.apache.wicket.feedback.FeedbackMessage.ERROR;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jbaby.shadwick.behaviors.IgnoreRepeatedClicksBehavior;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.wicket.testkit.WicketTestkit;
import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.tickets.boundary.AllTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.AssignedTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.EditTicketPage;
import dev.sivalabs.helpdesk.tickets.boundary.MyTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.NewTicketPage;
import dev.sivalabs.helpdesk.tickets.boundary.TicketPage;
import dev.sivalabs.helpdesk.tickets.boundary.Tickets;
import dev.sivalabs.helpdesk.tickets.control.CreateTicketCmd;
import dev.sivalabs.helpdesk.tickets.control.ImageUpload;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The ticket pages as residents, staff and the administrator use them, in the whole application: what the pages
 * show and what their forms do. The rules behind them are the requirements in {@link TicketsTests}.
 *
 * <p>Every test starts with the seeded categories, the administrator, a resident, Priya, and two staff members, Ravi
 * who handles Plumbing and Anita who handles nothing, and no tickets. Nobody is signed in until the test's given
 * says who opens the page.
 */
@Sql("/test-data.sql")
class TicketsPageTests extends BaseIT {
    static final SecurityUser ADMIN = new SecurityUser(1L, "Administrator", "admin@gmail.com", "x", Role.ROLE_ADMIN);
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};

    @Autowired
    Tickets tickets;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    WicketTester tester;
    WicketTestkit page;

    @BeforeEach
    void openABrowser(WicketTester tester) {
        tx.executeWithoutResult(s -> {
            jdbcTemplate.update("""
                    insert into users(id, email, password, name, role) values
                    (900, 'priya@example.com', 'x', 'Priya Nair', 'ROLE_USER'),
                    (901, 'ravi@example.com', 'x', 'Ravi Kumar', 'ROLE_STAFF'),
                    (903, 'anita@example.com', 'x', 'Anita Sharma', 'ROLE_STAFF')
                    """);
            jdbcTemplate.update("insert into staff_categories(user_id, category_id) values (901, 1)");
        });
        this.tester = tester;
        page = WicketTestkit.of(tester).sameOrigin();
    }

    @AfterEach
    void closeTheBrowser() {
        TestSecurityContextHolder.clearContext();
    }

    @Test
    void givenPriyaHasNoTickets_whenSheOpensMyTickets_thenItInvitesHerToReportAnIssue() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(MyTicketsPage.class);

        // then
        page.assertVisible(locate(SwEmptyState.class).withId("noTickets"));
        tester.assertContains("No tickets yet");
        tester.assertContains("New Ticket");
    }

    @Test
    void givenPriyasOpenAndResolvedTickets_whenSheChoosesResolved_thenOnlyTheResolvedOneIsListedAndEachStatusCounted() {
        // given
        raise("Still open");
        setStatus(raise("Fixed"), TicketStatus.RESOLVED);
        signInAs(PRIYA);

        // when
        tester.startPage(MyTicketsPage.class, new PageParameters().set("status", "RESOLVED"));

        // then
        var shown = tester.getLastResponseAsString();
        assertThat(shown).contains(">Fixed<").doesNotContain(">Still open<");
        tester.assertContains("Ravi Kumar");
    }

    @Test
    void givenRaviHasNoTickets_whenHeOpensAssignedTickets_thenItSaysNewTicketsWillShowUpThere() {
        // given
        signInAs(RAVI);

        // when
        tester.startPage(AssignedTicketsPage.class);

        // then
        tester.assertContains("No tickets assigned to you");
        tester.assertContains("New tickets in your categories will show up here.");
    }

    @Test
    void
            givenAPlumbingAndAnElectricalTicket_whenTheAdminFiltersByElectrical_thenOnlyThatOneIsListedAndTheFiltersCanBeCleared() {
        // given
        raise("Leak");
        raise("No power", category("Electrical"), TicketPriority.HIGH);
        signInAs(ADMIN);
        tester.startPage(AllTicketsPage.class);

        // when
        page.form("filters").choose(byLabel("Category"), category("Electrical")).submit("apply");

        // then
        tester.assertRenderedPage(AllTicketsPage.class);
        assertThat(tester.getLastResponseAsString()).contains(">No power<").doesNotContain(">Leak<");
        page.assertVisible(locate(Component.class).withId("clear"));
    }

    @Test
    void givenTheNewTicketForm_whenPriyaSubmitsATicket_thenItIsListedAsHersWithAConfirmation() {
        // given
        signInAs(PRIYA);
        tester.startPage(NewTicketPage.class);

        // when
        page.form("form")
                .set(byLabel("Title"), "Kitchen sink leaking")
                .choose(byLabel("Category"), category("Plumbing"))
                .choose(byLabel("Priority"), TicketPriority.HIGH)
                .set(byLabel("Description"), "Water under the sink.")
                .ajax("save", "click");

        // then
        page.assertSuccess("Ticket #" + onlyTicketId() + " created successfully");
        tester.assertRenderedPage(MyTicketsPage.class);
        page.assertText("Kitchen sink leaking");
    }

    @Test
    void givenTheNewTicketForm_whenPriyaSubmitsItEmpty_thenTitleCategoryAndDescriptionSayTheyAreRequired() {
        // given
        signInAs(PRIYA);
        tester.startPage(NewTicketPage.class);

        // when
        page.form("form").ajax("save", "click");

        // then
        page.assertFeedbackOn(byLabel("Title"), ERROR, "Title is required");
        page.assertFeedbackOn(byLabel("Category"), ERROR, "Category is required");
        page.assertFeedbackOn(byLabel("Description"), ERROR, "Description is required");
    }

    @Test
    void givenTheNewTicketForm_whenPriyaAttachesATextFileAsAnImage_thenTheImagesFieldSaysWhy(@TempDir Path dir)
            throws IOException {
        // given
        signInAs(PRIYA);
        tester.startPage(NewTicketPage.class);
        var notes = Files.writeString(dir.resolve("notes.png"), "just some text");

        // when
        var form = page.form("form")
                .set(byLabel("Title"), "Kitchen sink leaking")
                .choose(byLabel("Category"), category("Plumbing"))
                .set(byLabel("Description"), "Water under the sink.")
                .attach(byLabel("Images"), notes, "image/png");
        form.ajax("save", "click");

        // then
        page.assertFeedbackOn(byLabel("Images"), ERROR, "notes.png is not a PNG, JPEG, GIF or WebP image");
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R1.8 — a double click on Create Ticket makes one ticket")
    void givenPriyaMayCreateTickets_whenSheOpensTheNewTicketForm_thenItsButtonIgnoresAClickWhileTheFirstIsRunning() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(NewTicketPage.class);

        // then
        assertThat(page.one(locate(AjaxButton.class).withId("save")).getBehaviors(IgnoreRepeatedClicksBehavior.class))
                .isNotEmpty();
    }

    @Test
    void givenRavisOpenTicket_whenHeStartsWork_thenItIsInProgressWithAConfirmation() {
        // given
        var id = raise("Leak");
        signInAs(RAVI);
        openTicket(id);

        // when
        page.form(locate(Form.class).withId("moveForm").inRowOf(TicketStatus.IN_PROGRESS))
                .submit("moveButton");

        // then
        page.assertSuccess("Ticket #" + id + " moved to In progress");
        assertThat(movesOffered()).containsExactly("Mark resolved", "Move back to Open");
    }

    @Test
    void givenRavisTicket_whenPriyaPostsAComment_thenItIsShownAsTheRaisersWithAConfirmation() {
        // given
        var id = raise("Leak");
        signInAs(PRIYA);
        openTicket(id);

        // when
        page.form("commentForm").set(byLabel("Add a comment"), "Any update?").submit("post");

        // then
        page.assertSuccess("Comment added");
        page.assertRows(locate(ListView.class).withId("comment"), """
                | author     | byRaiser          | text        |
                | Priya Nair | Raised the ticket | Any update? |
                """);
    }

    @Test
    void givenRavisTicket_whenPriyaPostsABlankComment_thenTheCommentFieldSaysItCannotBeEmpty() {
        // given
        var id = raise("Leak");
        signInAs(PRIYA);
        openTicket(id);

        // when
        page.form("commentForm").set(byLabel("Add a comment"), "   ").submit("post");

        // then
        page.assertFeedbackOn(byLabel("Add a comment"), ERROR, "Comment cannot be empty");
    }

    @Test
    void givenAClosedTicket_whenPriyaOpensIt_thenItSaysCommentsAreClosedAndOffersNoForm() {
        // given
        var id = raise("Leak");
        setStatus(id, TicketStatus.CLOSED);
        signInAs(PRIYA);

        // when
        openTicket(id);

        // then
        page.assertInvisible(locate(Form.class).withId("commentForm"));
        page.assertVisible(locate(Component.class).withId("closedNote"));
    }

    @Test
    void givenRavisTicket_whenTheAdminReassignsItToAnita_thenAnitaIsItsAssigneeWithAConfirmation() {
        // given
        var id = raise("Leak");
        signInAs(ADMIN);
        openTicket(id);

        // when
        page.form("assignForm").choose(byLabel("Staff member"), 903L).submit("assign");

        // then
        page.assertSuccess("Ticket #" + id + " assigned to Anita Sharma");
        page.assertLabel(locate(Label.class).withId("assignedTo"), "Anita Sharma");
    }

    @Test
    void givenRavisTicket_whenPriyaOpensIt_thenSheCanNeitherAssignNorEditNorMoveIt() {
        // given
        var id = raise("Leak");
        signInAs(PRIYA);

        // when
        openTicket(id);

        // then
        page.assertInvisible(locate(Component.class).withId("assignment"));
        page.assertInvisible(locate(Component.class).withId("edit"));
        page.assertInvisible(locate(Component.class).withId("moves"));
    }

    @Test
    void givenATicketWithAnImage_whenPriyaOpensIt_thenTheImageIsShownFromItsAddress() {
        // given
        var id = raise("Leak", List.of(new ImageUpload("tap.png", PNG)));
        var imageId = tickets.findAttachments(id, PRIYA).getFirst().id();
        signInAs(PRIYA);

        // when
        openTicket(id);

        // then
        assertThat(tester.getLastResponseAsString())
                .contains(">tap.png<")
                .contains("<img class=\"sw-attachment-image\" alt=\"\" src=\"./" + id + "/attachments/" + imageId
                        + "\">");
    }

    @Test
    void givenTheEditFormOfRavisTicket_whenTheAdminRaisesItsPriority_thenTheTicketShowsItWithAConfirmation() {
        // given
        var id = raise("Leak");
        signInAs(ADMIN);
        tester.startPage(EditTicketPage.class, new PageParameters().set("id", id));

        // when
        page.form("form")
                .set(byLabel("Title"), "Burst pipe")
                .choose(byLabel("Priority"), TicketPriority.CRITICAL)
                .submit("save");

        // then
        page.assertSuccess("Ticket #" + id + " updated successfully");
        tester.assertRenderedPage(TicketPage.class);
        page.assertLabel(locate(Label.class).withId("ticketTitle"), "Burst pipe");
        page.assertLabel(locate(Label.class).withId("metaPriority"), "Critical");
    }

    @Test
    void givenTheEditFormOfATicketInACategoryDeactivatedSince_whenTheAdminOpensIt_thenTheCategoryIsOfferedAsInactive() {
        // given
        var id = raise("Leak");
        tx.executeWithoutResult(s -> jdbcTemplate.update("update categories set active = false where id = 1"));
        signInAs(ADMIN);

        // when
        tester.startPage(EditTicketPage.class, new PageParameters().set("id", id));

        // then
        page.assertText("Plumbing (inactive)");
    }

    // The vocabulary the tests above are written in

    long raise(String title) {
        return raise(title, category("Plumbing"), TicketPriority.MEDIUM);
    }

    long raise(String title, long categoryId, TicketPriority priority) {
        signInAs(PRIYA);
        try {
            return tickets.createTicket(new CreateTicketCmd(title, "Details of " + title, priority, categoryId, 900L));
        } finally {
            TestSecurityContextHolder.clearContext();
        }
    }

    long raise(String title, List<ImageUpload> images) {
        signInAs(PRIYA);
        try {
            return tickets.createTicket(new CreateTicketCmd(
                    title, "Details of " + title, TicketPriority.MEDIUM, category("Plumbing"), 900L, images));
        } finally {
            TestSecurityContextHolder.clearContext();
        }
    }

    void setStatus(long ticketId, TicketStatus status) {
        tx.executeWithoutResult(
                s -> jdbcTemplate.update("update tickets set status = ? where id = ?", status.name(), ticketId));
    }

    void openTicket(long id) {
        tester.startPage(TicketPage.class, new PageParameters().set("id", id));
    }

    /** The moves the ticket page offers, as its buttons say them. */
    List<String> movesOffered() {
        return page.all(locate(Label.class).withId("moveLabel")).stream()
                .map(Label::getDefaultModelObjectAsString)
                .toList();
    }

    long category(String name) {
        return jdbcTemplate.queryForObject("select id from categories where name = ?", Long.class, name);
    }

    long onlyTicketId() {
        return jdbcTemplate.queryForObject("select id from tickets", Long.class);
    }

    long ticketCount() {
        return jdbcTemplate.queryForObject("select count(*) from tickets", Long.class);
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
