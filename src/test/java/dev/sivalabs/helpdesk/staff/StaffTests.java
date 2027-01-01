package dev.sivalabs.helpdesk.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.staff.boundary.Staff;
import dev.sivalabs.helpdesk.staff.control.CreateStaffCmd;
import dev.sivalabs.helpdesk.staff.control.InvalidCategoryException;
import dev.sivalabs.helpdesk.staff.control.StaffDirectory;
import dev.sivalabs.helpdesk.staff.control.StaffMemberNotFoundException;
import dev.sivalabs.helpdesk.staff.control.UpdateStaffCmd;
import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import dev.sivalabs.helpdesk.users.control.CreateUserCmd;
import dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The staff component's requirements (see its {@code package-info.java}), one or more tests each.
 *
 * <p>Every test starts with the seeded categories, all active, with no staff and with the administrator signed in,
 * unless its given says otherwise.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
@RecordApplicationEvents
class StaffTests extends BaseIT {
    static final String INITIAL_PASSWORD = "secret123";

    @Autowired
    Staff staff;

    @Autowired
    StaffDirectory staffDirectory;

    @Autowired
    CategoryCatalog categories;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    UserAccounts users;

    @Autowired
    ApplicationEvents events;

    // R1: List staff

    @Test
    @DisplayName("R1.1 — lists every staff member, active and inactive, ordered by name")
    void givenAnActiveAndADeactivatedStaffMember_whenListingStaff_thenBothAreListedByName() {
        // given
        add(aValidStaffMember().with("name", "Zara Khan").with("email", "zara@example.com"));
        var arjun = add(aValidStaffMember().with("name", "Arjun Rao").with("email", "arjun@example.com"));
        staff.setStaffActive(arjun.id(), false);

        // when
        var listed = staff.findStaffMembers();

        // then
        assertThat(listed).extracting(StaffMember::name).containsExactly("Arjun Rao", "Zara Khan");
        assertThat(listed).extracting(StaffMember::active).containsExactly(false, true);
    }

    @Test
    @DisplayName("R1.2 — lists each staff member with their email, mobile and the categories they handle")
    void givenAStaffMemberHandlingTwoCategories_whenListingStaff_thenTheyAreListedWithEmailMobileAndCategories() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com").with("mobile", "9876543210"));
        staff.updateStaffMember(
                theChangesFor(ravi).handling("Plumbing", "Electrical").command());

        // when
        var listed = staff.findStaffMembers();

        // then
        assertThat(listed).singleElement().satisfies(member -> {
            assertThat(member.email()).isEqualTo("ravi@example.com");
            assertThat(member.mobile()).isEqualTo("9876543210");
            assertThat(member.categoryIds()).isEqualTo(idsOf("Plumbing", "Electrical"));
        });
    }

    @Test
    @DisplayName("R1.3 — does not list residents or administrators")
    void givenAResidentAndTheAdministrator_whenListingStaff_thenNeitherIsListed() {
        // given
        users.createUser(new CreateUserCmd("Priya Nair", "priya@example.com", INITIAL_PASSWORD, Role.ROLE_USER));

        // when
        var listed = staff.findStaffMembers();

        // then
        assertThat(listed).isEmpty();
    }

    // R2: Add a staff member

    @Test
    @DisplayName("R2.1 — lists an added staff member, with their email in lower case and handling no category")
    void givenAnEmailInMixedCase_whenAddingAStaffMember_thenTheyAreListedInLowerCaseHandlingNoCategory() {
        // given
        var ravi = aValidStaffMember().with("name", "Ravi Kumar").with("email", "Ravi@Example.com");

        // when
        staff.createStaffMember(ravi.command());

        // then
        assertThat(staff.findStaffMembers()).singleElement().satisfies(member -> {
            assertThat(member.name()).isEqualTo("Ravi Kumar");
            assertThat(member.email()).isEqualTo("ravi@example.com");
            assertThat(member.categoryIds()).isEmpty();
        });
    }

    @Test
    @DisplayName("R2.2 — lets an added staff member sign in with their email and initial password")
    void givenANewStaffMember_whenTheySignInWithTheirEmailAndInitialPassword_thenTheyAreSignedIn() {
        // given
        add(aValidStaffMember().with("email", "ravi@example.com"));
        TestSecurityContextHolder.clearContext();

        // when
        var signIn = signIn("ravi@example.com");

        // then
        assertThat(signIn).hasRedirectedUrl("/home");
    }

    @Test
    @DisplayName("R2.3 — stores an added staff member's mobile and permanent address trimmed")
    void givenProfileValuesWithSurroundingSpaces_whenAddingAStaffMember_thenTheyAreStoredTrimmed() {
        // given
        var ravi = aValidStaffMember().with("mobile", " 9876543210 ").with("permanentAddress", "  12 Gandhi Street ");

        // when
        staff.createStaffMember(ravi.command());

        // then
        assertThat(staff.findStaffMembers()).singleElement().satisfies(member -> {
            assertThat(member.mobile()).isEqualTo("9876543210");
            assertThat(member.permanentAddress()).isEqualTo("12 Gandhi Street");
        });
    }

    @Test
    @DisplayName("R2.4 — stores a staff member added with a blank permanent address without one")
    void givenABlankPermanentAddress_whenAddingAStaffMember_thenTheyAreStoredWithoutOne() {
        // given
        var ravi = aValidStaffMember().with("permanentAddress", "   ");

        // when
        staff.createStaffMember(ravi.command());

        // then
        assertThat(staff.findStaffMembers())
                .singleElement()
                .satisfies(member -> assertThat(member.permanentAddress()).isNull());
    }

    @ParameterizedTest(name = "blank {0}")
    @ValueSource(strings = {"name", "email", "password", "mobile"})
    @DisplayName("R2.5 — rejects a staff member with a blank name, email, initial password or mobile")
    void givenABlankRequiredValue_whenAddingAStaffMember_thenTheStaffMemberIsRejectedForThatValue(String value) {
        // given
        var ravi = aValidStaffMember().with(value, " ");

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(ravi.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @Test
    @DisplayName("R2.6 — rejects a staff member whose email is not a valid email address")
    void givenAnInvalidEmail_whenAddingAStaffMember_thenTheStaffMemberIsRejectedForTheEmail() {
        // given
        var ravi = aValidStaffMember().with("email", "not-an-email");

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(ravi.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("email");
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @Test
    @DisplayName("R2.7 — rejects a staff member whose initial password is shorter than 8 characters")
    void givenAPasswordOf7Characters_whenAddingAStaffMember_thenTheStaffMemberIsRejectedForThePassword() {
        // given
        var ravi = aValidStaffMember().with("password", "secret1");

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(ravi.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("password");
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @ParameterizedTest(name = "mobile {0}")
    @ValueSource(strings = {"12ab", "987654321", "9876543210123456", "+91 98765 43210"})
    @DisplayName("R2.8 — rejects a staff member whose mobile is not 10 to 15 digits with an optional leading +")
    void givenAnInvalidMobile_whenAddingAStaffMember_thenTheStaffMemberIsRejectedForTheMobile(String mobile) {
        // given
        var ravi = aValidStaffMember().with("mobile", mobile);

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(ravi.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("mobile");
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @Test
    @DisplayName("R2.8 — accepts a mobile of 10 to 15 digits with a leading +, with spaces around it")
    void givenAMobileWithALeadingPlusAndSurroundingSpaces_whenAddingAStaffMember_thenTheStaffMemberIsAdded() {
        // given
        var ravi = aValidStaffMember().with("mobile", " +919876543210 ");

        // when
        staff.createStaffMember(ravi.command());

        // then
        assertThat(staff.findStaffMembers()).extracting(StaffMember::mobile).containsExactly("+919876543210");
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @CsvSource({"name, 101", "permanentAddress, 501"})
    @DisplayName("R2.9 — rejects a name over 100 or a permanent address over 500 characters")
    void givenAValueOverItsMaximumLength_whenAddingAStaffMember_thenTheStaffMemberIsRejectedForThatValue(
            String value, int length) {
        // given
        var ravi = aValidStaffMember().with(value, "x".repeat(length));

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(ravi.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @Test
    @DisplayName("R2.10 — rejects a staff member whose email another user already has, ignoring case")
    void givenTheAdministratorsEmailInUpperCase_whenAddingAStaffMember_thenTheStaffMemberIsRejected() {
        // given
        var ravi = aValidStaffMember().with("email", "ADMIN@gmail.com");

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(ravi.command()));

        // then
        assertThat(rejection).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @ParameterizedTest(name = "{1} times {0}")
    @CsvSource({"x, 73", "ä, 37"})
    @DisplayName("R2.11 — rejects a staff member whose initial password is longer than 72 bytes")
    void givenAPasswordOver72Bytes_whenAddingAStaffMember_thenTheStaffMemberIsRejectedForThePassword(
            String character, int times) {
        // given
        var person = aValidStaffMember().with("password", character.repeat(times));

        // when
        var rejection = catchThrowable(() -> staff.createStaffMember(person.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("password");
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @Test
    @DisplayName("R2.11 — accepts an initial password of 72 bytes")
    void givenAPasswordOf72Bytes_whenAddingAStaffMember_thenTheStaffMemberIsAdded() {
        // given
        var person = aValidStaffMember().with("password", "x".repeat(72));

        // when
        staff.createStaffMember(person.command());

        // then
        assertThat(staff.findStaffMembers()).hasSize(1);
    }

    // R3: Update a staff member

    @Test
    @DisplayName("R3.1 — stores an updated staff member's name, email in lower case, mobile, address and categories")
    void givenAStaffMember_whenUpdatingAllTheirDetails_thenTheNewDetailsAreStored() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com"));

        // when
        staff.updateStaffMember(theChangesFor(ravi)
                .with("name", "Ravi Plumber")
                .with("email", "Ravi.P@Example.com")
                .with("mobile", "9123456780")
                .with("permanentAddress", "12 Gandhi Street, Chennai")
                .handling("Plumbing", "Electrical")
                .command());

        // then
        assertThat(staff.getStaffMember(ravi.id())).satisfies(member -> {
            assertThat(member.name()).isEqualTo("Ravi Plumber");
            assertThat(member.email()).isEqualTo("ravi.p@example.com");
            assertThat(member.mobile()).isEqualTo("9123456780");
            assertThat(member.permanentAddress()).isEqualTo("12 Gandhi Street, Chennai");
            assertThat(member.categoryIds()).isEqualTo(idsOf("Plumbing", "Electrical"));
        });
    }

    @Test
    @DisplayName("R3.2 — stores a staff member updated with no categories as handling none")
    void givenAStaffMemberHandlingPlumbing_whenUpdatingThemWithNoCategories_thenTheyHandleNone() {
        // given
        var ravi = add(aValidStaffMember());
        staff.updateStaffMember(theChangesFor(ravi).handling("Plumbing").command());

        // when
        staff.updateStaffMember(theChangesFor(ravi).handling().command());

        // then
        assertThat(staff.getStaffMember(ravi.id()).categoryIds()).isEmpty();
    }

    @Test
    @DisplayName("R3.3 — rejects an update that gives a staff member an inactive category they don't handle yet")
    void givenAnInactiveCategory_whenGivingItToAStaffMember_thenTheUpdateIsRejected() {
        // given
        var ravi = add(aValidStaffMember());
        deactivateTheCategory("Carpentry");

        // when
        var rejection = catchThrowable(() -> staff.updateStaffMember(theChangesFor(ravi)
                .with("name", "Ravi Carpenter")
                .handling("Carpentry")
                .command()));

        // then
        assertThat(rejection).isInstanceOf(InvalidCategoryException.class);
        assertThat(staff.getStaffMember(ravi.id())).satisfies(member -> {
            assertThat(member.name()).isEqualTo("Jane Staff");
            assertThat(member.categoryIds()).isEmpty();
        });
    }

    @Test
    @DisplayName("R3.4 — lets a staff member keep a category they handle that was deactivated since")
    void givenAStaffMemberHandlingACategoryDeactivatedSince_whenUpdatingThemKeepingIt_thenTheyStillHandleIt() {
        // given
        var ravi = add(aValidStaffMember());
        staff.updateStaffMember(theChangesFor(ravi).handling("Carpentry").command());
        deactivateTheCategory("Carpentry");

        // when
        staff.updateStaffMember(theChangesFor(ravi)
                .with("name", "Ravi Carpenter")
                .handling("Carpentry")
                .command());

        // then
        assertThat(staff.getStaffMember(ravi.id())).satisfies(member -> {
            assertThat(member.name()).isEqualTo("Ravi Carpenter");
            assertThat(member.categoryIds()).isEqualTo(idsOf("Carpentry"));
        });
    }

    @ParameterizedTest(name = "{0} \"{1}\"")
    @CsvSource({"name, ' '", "email, ' '", "email, not-an-email", "mobile, 12ab", "mobile, ' '"})
    @DisplayName("R3.5 — rejects an update with a blank or invalid name, email or mobile")
    void givenAnInvalidValue_whenUpdatingAStaffMember_thenTheUpdateIsRejectedForThatValue(String value, String to) {
        // given
        var ravi = add(aValidStaffMember());

        // when
        var rejection = catchThrowable(() ->
                staff.updateStaffMember(theChangesFor(ravi).with(value, to).command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(staff.getStaffMember(ravi.id())).isEqualTo(ravi);
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @CsvSource({"name, 101", "permanentAddress, 501"})
    @DisplayName("R3.5 — rejects an update with a name over 100 or a permanent address over 500 characters")
    void givenAValueOverItsMaximumLength_whenUpdatingAStaffMember_thenTheUpdateIsRejectedForThatValue(
            String value, int length) {
        // given
        var ravi = add(aValidStaffMember());

        // when
        var rejection = catchThrowable(() -> staff.updateStaffMember(
                theChangesFor(ravi).with(value, "x".repeat(length)).command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(staff.getStaffMember(ravi.id())).isEqualTo(ravi);
    }

    @Test
    @DisplayName("R3.6 — rejects an update to an email another user already has, ignoring case")
    void givenTheAdministratorsEmailInUpperCase_whenUpdatingAStaffMemberToIt_thenTheUpdateIsRejected() {
        // given
        var ravi = add(aValidStaffMember());

        // when
        var rejection = catchThrowable(() -> staff.updateStaffMember(
                theChangesFor(ravi).with("email", "ADMIN@gmail.com").command()));

        // then
        assertThat(rejection).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(staff.getStaffMember(ravi.id())).isEqualTo(ravi);
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {1, 9999})
    @DisplayName("R3.7 — reports that the staff member was not found for an administrator's or an unknown id")
    void givenAnIdThatIsNotAStaffMembers_whenUpdatingIt_thenTheStaffMemberIsNotFound(long id) {
        // given
        var changes = aValidStaffMember().changesFor(id);

        // when
        var rejection = catchThrowable(() -> staff.updateStaffMember(changes));

        // then
        assertThat(rejection).isInstanceOf(StaffMemberNotFoundException.class);
    }

    // R4: Deactivate and activate a staff member

    @Test
    @DisplayName("R4.1 — lists a deactivated staff member as inactive and refuses them sign-in")
    void givenAnActiveStaffMember_whenDeactivatingThem_thenTheyAreInactiveAndCannotSignIn() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com"));

        // when
        staff.setStaffActive(ravi.id(), false);

        // then
        assertThat(staff.getStaffMember(ravi.id()).active()).isFalse();
        TestSecurityContextHolder.clearContext();
        assertThat(signIn("ravi@example.com")).hasRedirectedUrl("/login?error");
    }

    @Test
    @DisplayName("R4.2 — publishes StaffDeactivatedEvent when an active staff member is deactivated")
    void givenAnActiveStaffMember_whenDeactivatingThem_thenStaffDeactivatedEventIsPublished() {
        // given
        var ravi = add(aValidStaffMember());

        // when
        staff.setStaffActive(ravi.id(), false);

        // then
        assertThat(events.stream(StaffDeactivatedEvent.class)).containsExactly(new StaffDeactivatedEvent(ravi.id()));
    }

    @Test
    @DisplayName("R4.3 — publishes nothing when an inactive staff member is deactivated again")
    void givenAnInactiveStaffMember_whenDeactivatingThemAgain_thenNoEventIsPublished() {
        // given
        var ravi = add(aValidStaffMember());
        staff.setStaffActive(ravi.id(), false);
        events.clear();

        // when
        staff.setStaffActive(ravi.id(), false);

        // then
        assertThat(events.stream(StaffDeactivatedEvent.class)).isEmpty();
    }

    @Test
    @DisplayName("R4.4 — lists an activated staff member as active and lets them sign in")
    void givenAnInactiveStaffMember_whenActivatingThem_thenTheyAreActiveAndCanSignIn() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com"));
        staff.setStaffActive(ravi.id(), false);

        // when
        staff.setStaffActive(ravi.id(), true);

        // then
        assertThat(staff.getStaffMember(ravi.id()).active()).isTrue();
        TestSecurityContextHolder.clearContext();
        assertThat(signIn("ravi@example.com")).hasRedirectedUrl("/home");
    }

    @Test
    @DisplayName("R4.5 — signs out a staff member who is signed in when they are deactivated")
    void givenAStaffMemberSignedInInTheirBrowser_whenDeactivatingThem_thenTheirNextRequestIsAVisitors() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com"));
        var ravisBrowser = theSessionOf("ravi@example.com");

        // when
        staff.setStaffActive(ravi.id(), false);

        // then
        TestSecurityContextHolder.clearContext();
        assertThat(mvc.get().uri("/home").session(ravisBrowser)).hasRedirectedUrl("/login");
        assertThat(ravisBrowser.isInvalid()).isTrue();
    }

    @ParameterizedTest(name = "id {0}, active: {1}")
    @CsvSource({"1, false", "1, true", "9999, false", "9999, true"})
    @DisplayName("R4.6 — reports that the staff member was not found for an administrator's or an unknown id")
    void givenAnIdThatIsNotAStaffMembers_whenDeactivatingOrActivatingIt_thenTheStaffMemberIsNotFound(
            long id, boolean active) {
        // when
        var rejection = catchThrowable(() -> staff.setStaffActive(id, active));

        // then
        assertThat(rejection).isInstanceOf(StaffMemberNotFoundException.class);
    }

    // R5: Offer staff to other components

    @Test
    @DisplayName("R5.1 — offers the ids of the active staff members who handle a category, in ascending order")
    void givenThreeElectriciansOneInactive_whenAskingWhoHandlesElectrical_thenTheActiveOnesAreOfferedInIdOrder() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com"));
        var anita = add(aValidStaffMember().with("email", "anita@example.com"));
        var kiran = add(aValidStaffMember().with("email", "kiran@example.com"));
        add(aValidStaffMember().with("email", "gopal@example.com"));
        for (var electrician : List.of(kiran, anita, ravi)) {
            staff.updateStaffMember(
                    theChangesFor(electrician).handling("Electrical").command());
        }
        staff.setStaffActive(anita.id(), false);

        // when
        var offered =
                staffDirectory.findActiveStaffIdsHandling(category("Electrical").id());

        // then
        assertThat(offered).containsExactly(ravi.id(), kiran.id());
    }

    @Test
    @DisplayName("R5.2 — tells whether an id is an active staff member's")
    void givenAnActiveAndAnInactiveStaffMember_whenAskingWhoIsActiveStaff_thenOnlyTheActiveOneIs() {
        // given
        var ravi = add(aValidStaffMember().with("email", "ravi@example.com"));
        var anita = add(aValidStaffMember().with("email", "anita@example.com"));
        staff.setStaffActive(anita.id(), false);

        // when
        var answers = List.of(
                staffDirectory.isActiveStaff(ravi.id()),
                staffDirectory.isActiveStaff(anita.id()),
                staffDirectory.isActiveStaff(1L));

        // then
        assertThat(answers).containsExactly(true, false, false);
    }

    // R6: Only an admin manages staff

    @Test
    @DisplayName("R6.1 — refuses a staff member who adds a staff member")
    void givenAStaffMemberSignedIn_whenAddingAStaffMember_thenTheyAreRefused() {
        // given
        signInAsStaffMember();

        // when
        var refusal =
                catchThrowable(() -> staff.createStaffMember(aValidStaffMember().command()));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(staff.findStaffMembers()).isEmpty();
    }

    @Test
    @DisplayName("R6.1 — refuses a staff member who updates, deactivates or activates a staff member")
    void givenAStaffMemberSignedIn_whenChangingAnotherStaffMember_thenEachChangeIsRefused() {
        // given
        var ravi = add(aValidStaffMember());
        signInAsStaffMember();

        // when
        var refusals = List.of(
                catchThrowable(() -> staff.updateStaffMember(
                        theChangesFor(ravi).with("name", "Someone Else").command())),
                catchThrowable(() -> staff.setStaffActive(ravi.id(), false)),
                catchThrowable(() -> staff.setStaffActive(ravi.id(), true)));

        // then
        assertThat(refusals).allSatisfy(refusal -> assertThat(refusal).isInstanceOf(AccessDeniedException.class));
        assertThat(staff.getStaffMember(ravi.id())).isEqualTo(ravi);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/staff", "/admin/staff/new", "/admin/staff/1/edit"})
    @DisplayName("R6.2 — refuses a staff member access to the staff pages")
    void givenAStaffMemberSignedIn_whenOpeningAStaffPage_thenAccessIsRefused(String page) {
        // given
        signInAsStaffMember();

        // when
        var response = mvc.get().uri(page);

        // then
        assertThat(response).hasStatus(403);
    }

    @Test
    @DisplayName("R6.2 — refuses a resident who posts to the staff pages")
    void givenAResidentSignedIn_whenPostingToTheStaffPage_thenAccessIsRefused() {
        // given
        signInAs(new SecurityUser(98L, "Priya Nair", "priya@example.com", "secret", Role.ROLE_USER));

        // when
        var response = mvc.post().uri("/admin/staff").with(csrf());

        // then
        assertThat(response).hasStatus(403);
    }

    // The vocabulary the tests above are written in

    /** A staff member that meets every rule; {@link NewStaffMember#with} changes one value. */
    static NewStaffMember aValidStaffMember() {
        return new NewStaffMember();
    }

    static final class NewStaffMember {
        String name = "Jane Staff";
        String email = "jane.staff@example.com";
        String password = INITIAL_PASSWORD;
        String mobile = "9876543210";
        String permanentAddress = "12 Gandhi Street, Chennai";

        NewStaffMember with(String value, String to) {
            switch (value) {
                case "name" -> name = to;
                case "email" -> email = to;
                case "password" -> password = to;
                case "mobile" -> mobile = to;
                case "permanentAddress" -> permanentAddress = to;
                default -> throw new IllegalArgumentException("A staff member has no " + value);
            }
            return this;
        }

        CreateStaffCmd command() {
            return new CreateStaffCmd(name, email, password, mobile, permanentAddress);
        }

        /** These details as the changes for the id, handling no category. */
        UpdateStaffCmd changesFor(long id) {
            return new UpdateStaffCmd(id, name, email, mobile, permanentAddress, Set.of());
        }
    }

    /** The staff member's current details, as changes; {@link Changes#with} and {@link Changes#handling} alter them. */
    Changes theChangesFor(StaffMember member) {
        return new Changes(staff.getStaffMember(member.id()));
    }

    final class Changes {
        final Long id;
        String name;
        String email;
        String mobile;
        String permanentAddress;
        Set<Long> categoryIds;

        Changes(StaffMember member) {
            id = member.id();
            name = member.name();
            email = member.email();
            mobile = member.mobile();
            permanentAddress = member.permanentAddress();
            categoryIds = member.categoryIds();
        }

        Changes with(String value, String to) {
            switch (value) {
                case "name" -> name = to;
                case "email" -> email = to;
                case "mobile" -> mobile = to;
                case "permanentAddress" -> permanentAddress = to;
                default -> throw new IllegalArgumentException("A staff member has no " + value);
            }
            return this;
        }

        Changes handling(String... categoryNames) {
            categoryIds = idsOf(categoryNames);
            return this;
        }

        UpdateStaffCmd command() {
            return new UpdateStaffCmd(id, name, email, mobile, permanentAddress, categoryIds);
        }
    }

    StaffMember add(NewStaffMember newStaffMember) {
        staff.createStaffMember(newStaffMember.command());
        return staff.findStaffMembers().stream()
                .filter(member -> member.email().equals(newStaffMember.email.toLowerCase()))
                .findFirst()
                .orElseThrow();
    }

    /** Deactivates the category as the categories component does it; its own tests cover how. */
    void deactivateTheCategory(String name) {
        tx.executeWithoutResult(s -> jdbcTemplate.update(
                "update categories set active = false where id = ?",
                category(name).id()));
    }

    Category category(String name) {
        return categories.findAllCategories().stream()
                .filter(category -> category.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No category named " + name));
    }

    Set<Long> idsOf(String... categoryNames) {
        return Arrays.stream(categoryNames)
                .map(name -> category(name).id())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** The values a rejection names, as the command's component names. */
    static List<String> rejectedValues(Throwable rejection) {
        assertThat(rejection).isInstanceOf(ConstraintViolationException.class);
        return ((ConstraintViolationException) rejection)
                .getConstraintViolations().stream()
                        .map(StaffTests::valueOf)
                        .distinct()
                        .toList();
    }

    private static String valueOf(ConstraintViolation<?> violation) {
        String name = "";
        for (var node : violation.getPropertyPath()) {
            name = node.getName();
        }
        return name;
    }

    /** Signs in with the email and the initial password, as the sign-in form does. */
    MockMvcTester.MockMvcRequestBuilder signIn(String email) {
        return mvc.post().uri("/login").with(csrf()).param("username", email).param("password", INITIAL_PASSWORD);
    }

    /** The session of a browser someone signed in with; whoever is signed in for the test stays so. */
    MockHttpSession theSessionOf(String email) {
        var signedIn = TestSecurityContextHolder.getContext();
        TestSecurityContextHolder.clearContext();
        var session = (MockHttpSession) signIn(email).exchange().getRequest().getSession();
        assertThat(mvc.get().uri("/home").session(session)).hasStatusOk();
        TestSecurityContextHolder.setContext(signedIn);
        return session;
    }

    static void signInAsStaffMember() {
        signInAs(new SecurityUser(99L, "Anita Staff", "anita.staff@example.com", "secret", Role.ROLE_STAFF));
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
