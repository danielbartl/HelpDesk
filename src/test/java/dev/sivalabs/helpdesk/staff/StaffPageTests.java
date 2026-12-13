package dev.sivalabs.helpdesk.staff;

import static dev.jbaby.wicket.testkit.locator.Locator.byLabel;
import static dev.jbaby.wicket.testkit.locator.Locator.locate;
import static org.apache.wicket.feedback.FeedbackMessage.ERROR;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwTable;
import dev.jbaby.wicket.testkit.WicketTestkit;
import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.BrowserLikeWicketTester;
import dev.sivalabs.helpdesk.categories.boundary.CategoryAPI;
import dev.sivalabs.helpdesk.categories.boundary.CategoryDto;
import dev.sivalabs.helpdesk.staff.boundary.AddStaffMemberPage;
import dev.sivalabs.helpdesk.staff.boundary.EditStaffMemberPage;
import dev.sivalabs.helpdesk.staff.boundary.StaffPage;
import dev.sivalabs.helpdesk.staff.control.CreateStaffCmd;
import dev.sivalabs.helpdesk.staff.control.StaffService;
import dev.sivalabs.helpdesk.staff.control.UpdateStaffCmd;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.ListMultipleChoice;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The staff pages as the administrator uses them, in the whole application: what the pages show and what their forms
 * do. The rules behind them are the requirements in {@link StaffTests}.
 *
 * <p>Every test starts with the seeded categories, all active, with no staff and with the administrator signed in.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
class StaffPageTests extends BaseIT {
    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    StaffService staff;

    @Autowired
    CategoryAPI categories;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    WicketTester tester;
    WicketTestkit page;

    @BeforeEach
    void openABrowser() {
        tester = new BrowserLikeWicketTester(applicationContext);
        page = WicketTestkit.of(tester);
    }

    @AfterEach
    void closeTheBrowser() {
        tester.destroy();
    }

    @Test
    void givenNoStaff_whenTheAdminOpensTheStaffPage_thenItSaysThereIsNoStaffYet() {
        // given no staff

        // when
        tester.startPage(StaffPage.class);

        // then
        page.assertVisible(locate(SwEmptyState.class).withId("empty"));
        page.assertInvisible(locate(SwTable.class).withId("table"));
        tester.assertContains("No staff yet");
    }

    @Test
    void givenAnActiveAndAnInactiveStaffMember_whenTheAdminOpensTheStaffPage_thenTheyAreListedByNameWithTheirStatus() {
        // given
        staffMember("Ravi Kumar", "ravi@example.com");
        var anita = staffMember("Anita Sharma", "anita@example.com");
        staff.setStaffActive(anita.id(), false);

        // when
        tester.startPage(StaffPage.class);

        // then
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name         | email             | mobile     | status   |
                | Anita Sharma | anita@example.com | 9876543210 | Inactive |
                | Ravi Kumar   | ravi@example.com  | 9876543210 | Active   |
                """);
    }

    @Test
    void givenAStaffMemberHandlingTwoCategories_whenTheAdminOpensTheStaffPage_thenTheCategoriesAreShownByName() {
        // given
        var ravi = staffMember("Ravi Kumar", "ravi@example.com");
        handling(ravi, "Plumbing", "Electrical");

        // when
        tester.startPage(StaffPage.class);

        // then
        assertThat(shownCategories()).containsExactly("Electrical", "Plumbing");
    }

    @Test
    void givenTheAddStaffMemberForm_whenTheAdminSubmitsANewStaffMember_thenTheyAreListedWithAConfirmation() {
        // given
        tester.startPage(AddStaffMemberPage.class);

        // when
        page.form("form")
                .set(byLabel("Name"), "Ravi Kumar")
                .set(byLabel("Email"), "Ravi@Example.com")
                .set(byLabel("Initial password"), "secret123")
                .set(byLabel("Mobile"), " 9876543210 ")
                .set(byLabel("Permanent address"), "12 Gandhi Street, Chennai")
                .submit("save");

        // then
        page.assertSuccess("Staff member created successfully");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name       | email            | mobile     | status |
                | Ravi Kumar | ravi@example.com | 9876543210 | Active |
                """);
    }

    @Test
    void givenTheAddStaffMemberForm_whenTheAdminSubmitsItEmpty_thenEachRequiredFieldSaysItIsRequired() {
        // given
        tester.startPage(AddStaffMemberPage.class);

        // when
        page.form("form").submit("save");

        // then
        page.assertFeedbackOn(byLabel("Name"), ERROR, "Name is required");
        page.assertFeedbackOn(byLabel("Email"), ERROR, "Email is required");
        page.assertFeedbackOn(byLabel("Initial password"), ERROR, "Password is required");
        page.assertFeedbackOn(byLabel("Mobile"), ERROR, "Mobile is required");
    }

    @Test
    void
            givenTheEditFormOfAStaffMember_whenTheAdminRenamesThemAndGivesThemTwoCategories_thenTheyAreListedSoWithAConfirmation() {
        // given
        openTheEditPageOf(staffMember("Ravi Kumar", "ravi@example.com"));

        // when
        page.form("form")
                .set(byLabel("Name"), "Ravi Electrician")
                .chooseMultiple(
                        byLabel("Categories"),
                        category("Electrical").id(),
                        category("Plumbing").id())
                .submit("save");

        // then
        page.assertSuccess("Staff member updated successfully");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name             | email            | status |
                | Ravi Electrician | ravi@example.com | Active |
                """);
        assertThat(shownCategories()).containsExactly("Electrical", "Plumbing");
    }

    @Test
    void givenTheEditFormOfAStaffMember_whenTheAdminEntersAnInvalidEmailAndMobile_thenBothFieldsSayWhy() {
        // given
        openTheEditPageOf(staffMember("Ravi Kumar", "ravi@example.com"));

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
    void givenAStaffMemberHandlingACategoryDeactivatedSince_whenTheAdminOpensTheirEditPage_thenItIsOfferedAsInactive() {
        // given
        var ravi = staffMember("Ravi Kumar", "ravi@example.com");
        handling(ravi, "Carpentry");
        deactivateTheCategory("Carpentry");
        deactivateTheCategory("Gardening");

        // when
        openTheEditPageOf(ravi);

        // then
        assertThat(offeredCategories())
                .contains("Carpentry (inactive)", "Plumbing")
                .doesNotContain("Gardening", "Gardening (inactive)");
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(strings = {"1", "9999", "abc"})
    void givenAnIdThatIsNotAStaffMembers_whenTheAdminOpensItsEditPage_thenThePageIsNotFound(String id) {
        // given an administrator's, an unknown and a malformed id
        tester.setExposeExceptions(false); // answer as the application does, through its exception mapper

        // when
        tester.startPage(EditStaffMemberPage.class, new PageParameters().set("id", id));

        // then
        assertThat(tester.getLastResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void givenAnActiveStaffMember_whenTheAdminDeactivatesThemInTheList_thenTheyAreListedAsInactiveWithAConfirmation() {
        // given
        var ravi = staffMember("Ravi Kumar", "ravi@example.com");
        tester.startPage(StaffPage.class);

        // when
        page.form(locate(Form.class).withId("toggle").inRowOf(ravi)).submit("toggleButton");

        // then
        page.assertSuccess("Staff member deactivated; their open tickets were reassigned");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name       | status   |
                | Ravi Kumar | Inactive |
                """);
    }

    @Test
    void givenAnInactiveStaffMember_whenTheAdminActivatesThemInTheList_thenTheyAreListedAsActiveWithAConfirmation() {
        // given
        var ravi = staffMember("Ravi Kumar", "ravi@example.com");
        staff.setStaffActive(ravi.id(), false);
        tester.startPage(StaffPage.class);

        // when
        page.form(locate(Form.class).withId("toggle").inRowOf(staff.getStaffMember(ravi.id())))
                .submit("toggleButton");

        // then
        page.assertSuccess("Staff member activated");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name       | status |
                | Ravi Kumar | Active |
                """);
    }

    // The vocabulary the tests above are written in

    StaffMember staffMember(String name, String email) {
        staff.createStaffMember(new CreateStaffCmd(name, email, "secret123", "9876543210", null));
        return staff.findStaffMembers().stream()
                .filter(member -> member.email().equals(email))
                .findFirst()
                .orElseThrow();
    }

    void handling(StaffMember member, String... categoryNames) {
        Set<Long> ids =
                Arrays.stream(categoryNames).map(name -> category(name).id()).collect(Collectors.toSet());
        staff.updateStaffMember(new UpdateStaffCmd(
                member.id(), member.name(), member.email(), member.mobile(), member.permanentAddress(), ids));
    }

    /** Deactivates the category as the categories slice does it; its own tests cover how. */
    void deactivateTheCategory(String name) {
        tx.executeWithoutResult(s -> jdbcTemplate.update(
                "update categories set active = false where id = ?",
                category(name).id()));
    }

    CategoryDto category(String name) {
        return categories.findAllCategories().stream()
                .filter(category -> category.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No category named " + name));
    }

    void openTheEditPageOf(StaffMember member) {
        tester.startPage(EditStaffMemberPage.class, new PageParameters().set("id", member.id()));
    }

    /** The category badges the list shows, in its order. */
    List<String> shownCategories() {
        return page.all(locate(SwBadge.class).withId("category")).stream()
                .map(Label::getDefaultModelObjectAsString)
                .toList();
    }

    /** The categories the edit form offers, as it labels them. */
    @SuppressWarnings("unchecked")
    List<String> offeredCategories() {
        var choice = (ListMultipleChoice<Long>) page.one(byLabel("Categories"));
        return choice.getChoices().stream()
                .map(id -> String.valueOf(choice.getChoiceRenderer().getDisplayValue(id)))
                .toList();
    }
}
