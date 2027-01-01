package dev.sivalabs.helpdesk.residents;

import static dev.jbaby.wicket.testkit.locator.Locator.byLabel;
import static dev.jbaby.wicket.testkit.locator.Locator.locate;
import static org.apache.wicket.feedback.FeedbackMessage.ERROR;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwTable;
import dev.jbaby.wicket.testkit.WicketTestkit;
import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.residents.boundary.AddResidentPage;
import dev.sivalabs.helpdesk.residents.boundary.EditResidentPage;
import dev.sivalabs.helpdesk.residents.boundary.Residents;
import dev.sivalabs.helpdesk.residents.boundary.ResidentsPage;
import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;

/**
 * The resident pages as the administrator uses them, in the whole application: what the pages show and what their
 * form does. The rules behind them are the requirements in {@link ResidentsTests}.
 *
 * <p>Every test starts with no residents and with the administrator signed in.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
class ResidentsPageTests extends BaseIT {
    @Autowired
    Residents residents;

    WicketTester tester;
    WicketTestkit page;

    @BeforeEach
    void openABrowser(WicketTester tester) {
        this.tester = tester;
        page = WicketTestkit.of(tester).sameOrigin();
    }

    @Test
    void givenNoResidents_whenTheAdminOpensTheResidentsPage_thenItSaysThereAreNoResidentsYet() {
        // given no residents

        // when
        tester.startPage(ResidentsPage.class);

        // then
        page.assertVisible(locate(SwEmptyState.class).withId("empty"));
        page.assertInvisible(locate(SwTable.class).withId("table"));
        tester.assertContains("No residents yet");
    }

    @Test
    void givenTwoResidents_whenTheAdminOpensTheResidentsPage_thenTheyAreListedByNameWithTheirContactDetailsAndStatus() {
        // given
        residents.createResident(
                new CreateResidentCmd("Zara Khan", "zara@example.com", "secret123", "B-202", "+919876543210", null));
        residents.createResident(new CreateResidentCmd(
                "Arjun Rao", "arjun@example.com", "secret123", "A-101", "9876543210", "21 Marine Drive"));

        // when
        tester.startPage(ResidentsPage.class);

        // then
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name      | email             | flatNumber | mobile        | status |
                | Arjun Rao | arjun@example.com | A-101      | 9876543210    | Active |
                | Zara Khan | zara@example.com  | B-202      | +919876543210 | Active |
                """);
    }

    @Test
    void givenTheAddResidentForm_whenTheAdminSubmitsANewResident_thenTheyAreListedWithAConfirmation() {
        // given
        tester.startPage(AddResidentPage.class);

        // when
        page.form("form")
                .set(byLabel("Name"), "Jane Resident")
                .set(byLabel("Email"), "Jane@Example.com")
                .set(byLabel("Initial password"), "secret123")
                .set(byLabel("Flat number"), "A-101")
                .set(byLabel("Mobile"), "9876543210")
                .set(byLabel("Permanent address"), "21 Marine Drive, Kochi")
                .submit("save");

        // then
        page.assertSuccess("Resident created successfully");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name          | email            | flatNumber | mobile     | status |
                | Jane Resident | jane@example.com | A-101      | 9876543210 | Active |
                """);
    }

    @Test
    void givenTheAddResidentForm_whenTheAdminSubmitsItEmpty_thenEachRequiredFieldSaysItIsRequired() {
        // given
        tester.startPage(AddResidentPage.class);

        // when
        page.form("form").submit("save");

        // then
        page.assertFeedbackOn(byLabel("Name"), ERROR, "Name is required");
        page.assertFeedbackOn(byLabel("Email"), ERROR, "Email is required");
        page.assertFeedbackOn(byLabel("Initial password"), ERROR, "Password is required");
        page.assertFeedbackOn(byLabel("Flat number"), ERROR, "Flat number is required");
        page.assertFeedbackOn(byLabel("Mobile"), ERROR, "Mobile is required");
    }

    @Test
    void givenTheAddResidentForm_whenTheAdminSubmitsAnInvalidEmailShortPasswordAndInvalidMobile_thenEachFieldSaysWhy() {
        // given
        tester.startPage(AddResidentPage.class);

        // when
        page.form("form")
                .set(byLabel("Name"), "Jane Resident")
                .set(byLabel("Email"), "not-an-email")
                .set(byLabel("Initial password"), "short")
                .set(byLabel("Flat number"), "A-101")
                .set(byLabel("Mobile"), "12ab")
                .submit("save");

        // then
        page.assertFeedbackOn(byLabel("Email"), ERROR, "Enter a valid email address");
        page.assertFeedbackOn(byLabel("Initial password"), ERROR, "Password must be at least 8 characters");
        page.assertFeedbackOn(
                byLabel("Mobile"), ERROR, "Enter a valid mobile number (10 to 15 digits, optional leading +)");
    }

    @Test
    void givenTheAddResidentForm_whenTheAdminSubmitsTheEmailOfAnExistingUser_thenTheEmailFieldSaysItIsTaken() {
        // given
        tester.startPage(AddResidentPage.class);

        // when
        page.form("form")
                .set(byLabel("Name"), "Another Admin")
                .set(byLabel("Email"), "ADMIN@gmail.com")
                .set(byLabel("Initial password"), "secret123")
                .set(byLabel("Flat number"), "A-102")
                .set(byLabel("Mobile"), "9876543210")
                .submit("save");

        // then
        page.assertFeedbackOn(byLabel("Email"), ERROR, "A user with this email already exists");
    }

    @Test
    void givenAResident_whenTheAdminEditsThemFromTheList_thenTheNewDetailsAreListedWithAConfirmation() {
        // given
        var jane = resident("Jane Resident", "jane@example.com");
        tester.startPage(ResidentsPage.class);
        page.click(locate(BookmarkablePageLink.class).withId("edit").inRowOf(jane));

        // when
        page.form("form")
                .set(byLabel("Name"), "Jane Doe")
                .set(byLabel("Email"), "Jane.Doe@Example.com")
                .set(byLabel("Flat number"), "B-202")
                .set(byLabel("Mobile"), "+919123456780")
                .submit("save");

        // then
        page.assertSuccess("Resident updated successfully");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name     | email                | flatNumber | mobile        | status |
                | Jane Doe | jane.doe@example.com | B-202      | +919123456780 | Active |
                """);
    }

    @Test
    void givenTheEditFormOfAResident_whenTheAdminSavesItUnchanged_thenEveryDetailIsKept() {
        // given
        var jane = resident("Jane Resident", "jane@example.com");
        openTheEditPageOf(jane);

        // when
        page.form("form").submit("save");

        // then
        page.assertSuccess("Resident updated successfully");
        assertThat(residents.getResident(jane.id())).isEqualTo(jane);
    }

    @Test
    void givenTheEditFormOfAResident_whenTheAdminEntersAnInvalidEmailAndMobile_thenBothFieldsSayWhy() {
        // given
        openTheEditPageOf(resident("Jane Resident", "jane@example.com"));

        // when
        page.form("form")
                .set(byLabel("Email"), "not-an-email")
                .set(byLabel("Mobile"), "12ab")
                .submit("save");

        // then
        page.assertFeedbackOn(byLabel("Email"), ERROR, "Enter a valid email address");
        page.assertFeedbackOn(
                byLabel("Mobile"), ERROR, "Enter a valid mobile number (10 to 15 digits, optional leading +)");
    }

    @Test
    void givenTheEditFormOfAResident_whenTheAdminEntersTheEmailOfAnotherUser_thenTheEmailFieldSaysItIsTaken() {
        // given
        openTheEditPageOf(resident("Jane Resident", "jane@example.com"));

        // when
        page.form("form").set(byLabel("Email"), "ADMIN@gmail.com").submit("save");

        // then
        page.assertFeedbackOn(byLabel("Email"), ERROR, "A user with this email already exists");
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(strings = {"1", "9999", "abc"})
    void givenAnIdThatIsNotAResidents_whenTheAdminOpensItsEditPage_thenThePageIsNotFound(String id) {
        // given an administrator's, an unknown and a malformed id
        tester.setExposeExceptions(false); // answer as a browser gets it: the starter maps the exception to its status

        // when
        tester.startPage(EditResidentPage.class, new PageParameters().set("id", id));

        // then
        page.assertStatus(404);
    }

    @Test
    void givenAnActiveResident_whenTheAdminDeactivatesThemInTheList_thenTheyAreListedAsInactiveWithAConfirmation() {
        // given
        var jane = resident("Jane Resident", "jane@example.com");
        tester.startPage(ResidentsPage.class);

        // when
        page.form(locate(Form.class).withId("toggle").inRowOf(jane)).submit("toggleButton");

        // then
        page.assertSuccess("Resident deactivated");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name          | status   |
                | Jane Resident | Inactive |
                """);
    }

    @Test
    void givenAnInactiveResident_whenTheAdminActivatesThemInTheList_thenTheyAreListedAsActiveWithAConfirmation() {
        // given
        var jane = resident("Jane Resident", "jane@example.com");
        residents.setResidentActive(jane.id(), false);
        tester.startPage(ResidentsPage.class);

        // when
        page.form(locate(Form.class).withId("toggle").inRowOf(residents.getResident(jane.id())))
                .submit("toggleButton");

        // then
        page.assertSuccess("Resident activated");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name          | status |
                | Jane Resident | Active |
                """);
    }

    // The vocabulary the tests above are written in

    Resident resident(String name, String email) {
        residents.createResident(
                new CreateResidentCmd(name, email, "secret123", "A-101", "9876543210", "21 Marine Drive, Kochi"));
        return residents.findResidents().stream()
                .filter(resident -> resident.email().equals(email))
                .findFirst()
                .orElseThrow();
    }

    void openTheEditPageOf(Resident resident) {
        tester.startPage(EditResidentPage.class, new PageParameters().set("id", resident.id()));
    }
}
