package dev.sivalabs.helpdesk.residents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.residents.boundary.Residents;
import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.control.ResidentNotFoundException;
import dev.sivalabs.helpdesk.residents.control.UpdateResidentCmd;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.users.control.CreateUserCmd;
import dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import dev.sivalabs.helpdesk.users.entity.UserAccount;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The residents component's requirements (see its {@code package-info.java}), one or more tests each.
 *
 * <p>Every test starts with no residents and with the administrator signed in, unless its given says otherwise.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
class ResidentsTests extends BaseIT {
    @Autowired
    Residents residents;

    @Autowired
    UserAccounts users;

    @Autowired
    TransactionTemplate tx;

    // R1: List residents

    @Test
    @DisplayName("R1.1 — lists every resident, active and inactive, ordered by name")
    void givenAnActiveAndADeactivatedResident_whenListingResidents_thenBothAreListedByName() {
        // given
        residents.createResident(aValidResident().with("name", "Zara Khan").command());
        residents.createResident(aValidResident()
                .with("name", "Arjun Rao")
                .with("email", "arjun@example.com")
                .command());
        deactivateTheAccountOf("arjun@example.com");

        // when
        var listed = residents.findResidents();

        // then
        assertThat(listed).extracting(Resident::name).containsExactly("Arjun Rao", "Zara Khan");
        assertThat(listed).extracting(Resident::active).containsExactly(false, true);
    }

    @Test
    @DisplayName("R1.2 — lists each resident with their email, flat number and mobile")
    void givenAResident_whenListingResidents_thenTheyAreListedWithTheirEmailFlatNumberAndMobile() {
        // given
        residents.createResident(aValidResident()
                .with("email", "jane@example.com")
                .with("flatNumber", "A-101")
                .with("mobile", "9876543210")
                .command());

        // when
        var listed = residents.findResidents();

        // then
        assertThat(listed).singleElement().satisfies(jane -> {
            assertThat(jane.email()).isEqualTo("jane@example.com");
            assertThat(jane.flatNumber()).isEqualTo("A-101");
            assertThat(jane.mobile()).isEqualTo("9876543210");
        });
    }

    @Test
    @DisplayName("R1.3 — does not list staff members or administrators")
    void givenAStaffMemberAndTheAdministrator_whenListingResidents_thenNeitherIsListed() {
        // given
        users.createUser(new CreateUserCmd("Anita Staff", "anita@example.com", "secret123", Role.ROLE_STAFF));

        // when
        var listed = residents.findResidents();

        // then
        assertThat(listed).isEmpty();
    }

    // R2: Add a resident

    @Test
    @DisplayName("R2.1 — lists an added resident, with their email in lower case")
    void givenAnEmailInMixedCase_whenAddingAResident_thenTheyAreListedWithTheEmailInLowerCase() {
        // given
        var jane = aValidResident().with("name", "Jane Resident").with("email", "Jane@Example.com");

        // when
        residents.createResident(jane.command());

        // then
        assertThat(residents.findResidents())
                .singleElement()
                .satisfies(resident -> assertThat(resident.name()).isEqualTo("Jane Resident"))
                .satisfies(resident -> assertThat(resident.email()).isEqualTo("jane@example.com"));
    }

    @Test
    @DisplayName("R2.2 — lets an added resident sign in with their email and initial password")
    void givenANewResident_whenTheySignInWithTheirEmailAndInitialPassword_thenTheyAreSignedIn() {
        // given
        residents.createResident(aValidResident()
                .with("email", "jane@example.com")
                .with("password", "secret123")
                .command());
        TestSecurityContextHolder.clearContext();

        // when
        var signIn = mvc.post()
                .uri("/login")
                .with(csrf())
                .param("username", "jane@example.com")
                .param("password", "secret123");

        // then
        assertThat(signIn).hasRedirectedUrl("/home");
    }

    @Test
    @DisplayName("R2.3 — stores an added resident's flat number, mobile and permanent address trimmed")
    void givenProfileValuesWithSurroundingSpaces_whenAddingAResident_thenTheyAreStoredTrimmed() {
        // given
        var jane = aValidResident()
                .with("flatNumber", " A-101 ")
                .with("mobile", " 9876543210 ")
                .with("permanentAddress", "  21 Marine Drive, Kochi ");

        // when
        residents.createResident(jane.command());

        // then
        assertThat(residents.findResidents()).singleElement().satisfies(resident -> {
            assertThat(resident.flatNumber()).isEqualTo("A-101");
            assertThat(resident.mobile()).isEqualTo("9876543210");
            assertThat(resident.permanentAddress()).isEqualTo("21 Marine Drive, Kochi");
        });
    }

    @Test
    @DisplayName("R2.4 — stores a resident added with a blank permanent address without one")
    void givenABlankPermanentAddress_whenAddingAResident_thenTheyAreStoredWithoutOne() {
        // given
        var jane = aValidResident().with("permanentAddress", "   ");

        // when
        residents.createResident(jane.command());

        // then
        assertThat(residents.findResidents())
                .singleElement()
                .satisfies(resident -> assertThat(resident.permanentAddress()).isNull());
    }

    @ParameterizedTest(name = "blank {0}")
    @ValueSource(strings = {"name", "email", "password", "flatNumber", "mobile"})
    @DisplayName("R2.5 — rejects a resident with a blank name, email, initial password, flat number or mobile")
    void givenABlankRequiredValue_whenAddingAResident_thenTheResidentIsRejectedForThatValue(String value) {
        // given
        var resident = aValidResident().with(value, " ");

        // when
        var rejection = catchThrowable(() -> residents.createResident(resident.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @Test
    @DisplayName("R2.6 — rejects a resident whose email is not a valid email address")
    void givenAnInvalidEmail_whenAddingAResident_thenTheResidentIsRejectedForTheEmail() {
        // given
        var resident = aValidResident().with("email", "not-an-email");

        // when
        var rejection = catchThrowable(() -> residents.createResident(resident.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("email");
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @Test
    @DisplayName("R2.7 — rejects a resident whose initial password is shorter than 8 characters")
    void givenAPasswordOf7Characters_whenAddingAResident_thenTheResidentIsRejectedForThePassword() {
        // given
        var resident = aValidResident().with("password", "secret1");

        // when
        var rejection = catchThrowable(() -> residents.createResident(resident.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("password");
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @ParameterizedTest(name = "mobile {0}")
    @ValueSource(strings = {"12ab", "987654321", "9876543210123456", "+91 98765 43210"})
    @DisplayName("R2.8 — rejects a resident whose mobile is not 10 to 15 digits with an optional leading +")
    void givenAnInvalidMobile_whenAddingAResident_thenTheResidentIsRejectedForTheMobile(String mobile) {
        // given
        var resident = aValidResident().with("mobile", mobile);

        // when
        var rejection = catchThrowable(() -> residents.createResident(resident.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("mobile");
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @Test
    @DisplayName("R2.8 — accepts a mobile of 10 to 15 digits with a leading +")
    void givenAMobileWithALeadingPlus_whenAddingAResident_thenTheResidentIsAdded() {
        // given
        var resident = aValidResident().with("mobile", "+919876543210");

        // when
        residents.createResident(resident.command());

        // then
        assertThat(residents.findResidents()).extracting(Resident::mobile).containsExactly("+919876543210");
    }

    @ParameterizedTest(name = "{0} of {1} characters")
    @CsvSource({"name, 101", "flatNumber, 21", "permanentAddress, 501"})
    @DisplayName("R2.9 — rejects a name over 100, a flat number over 20 or a permanent address over 500 characters")
    void givenAValueOverItsMaximumLength_whenAddingAResident_thenTheResidentIsRejectedForThatValue(
            String value, int length) {
        // given
        var resident = aValidResident().with(value, "x".repeat(length));

        // when
        var rejection = catchThrowable(() -> residents.createResident(resident.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @Test
    @DisplayName("R2.10 — rejects a resident whose email another user already has, ignoring case")
    void givenTheAdministratorsEmailInUpperCase_whenAddingAResident_thenTheResidentIsRejected() {
        // given
        var resident = aValidResident().with("email", "ADMIN@gmail.com");

        // when
        var rejection = catchThrowable(() -> residents.createResident(resident.command()));

        // then
        assertThat(rejection).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @ParameterizedTest(name = "{1} times {0}")
    @CsvSource({"x, 73", "ä, 37"})
    @DisplayName("R2.11 — rejects a resident whose initial password is longer than 72 bytes")
    void givenAPasswordOver72Bytes_whenAddingAResident_thenTheResidentIsRejectedForThePassword(
            String character, int times) {
        // given
        var person = aValidResident().with("password", character.repeat(times));

        // when
        var rejection = catchThrowable(() -> residents.createResident(person.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("password");
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @Test
    @DisplayName("R2.11 — accepts an initial password of 72 bytes")
    void givenAPasswordOf72Bytes_whenAddingAResident_thenTheResidentIsAdded() {
        // given
        var person = aValidResident().with("password", "x".repeat(72));

        // when
        residents.createResident(person.command());

        // then
        assertThat(accountsWithTheResidentRole()).hasSize(1);
    }

    // R3: Only an admin manages residents

    @Test
    @DisplayName("R3.1 — refuses a staff member who lists residents")
    void givenAStaffMemberSignedIn_whenListingResidents_thenTheyAreRefused() {
        // given
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> residents.findResidents());

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R3.1 — refuses a staff member who adds a resident")
    void givenAStaffMemberSignedIn_whenAddingAResident_thenTheyAreRefused() {
        // given
        signInAsStaffMember();

        // when
        var refusal =
                catchThrowable(() -> residents.createResident(aValidResident().command()));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(accountsWithTheResidentRole()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/residents", "/admin/residents/new", "/admin/residents/1/edit"})
    @DisplayName("R3.2 — refuses a staff member access to the resident pages")
    void givenAStaffMemberSignedIn_whenOpeningAResidentPage_thenAccessIsRefused(String page) {
        // given
        signInAsStaffMember();

        // when
        var response = mvc.get().uri(page);

        // then
        assertThat(response).hasStatus(403);
    }

    @Test
    @DisplayName("R3.2 — refuses a resident who posts to the resident pages")
    void givenAResidentSignedIn_whenPostingToTheResidentsPage_thenAccessIsRefused() {
        // given
        signInAs(new SecurityUser(98L, "Jane Resident", "jane@example.com", "secret", Role.ROLE_USER));

        // when
        var response = mvc.post().uri("/admin/residents").with(csrf());

        // then
        assertThat(response).hasStatus(403);
    }

    @Test
    @DisplayName("R3.3 — refuses a staff member who updates a resident")
    void givenAStaffMemberSignedIn_whenUpdatingAResident_thenTheyAreRefusedAndNothingChanges() {
        // given
        var jane = add(aValidResident());
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> residents.updateResident(
                theChangesFor(jane).with("name", "Jane Doe").command()));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(theAccountOf(jane).name()).isEqualTo("Jane Resident");
    }

    @ParameterizedTest(name = "active: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("R3.3 — refuses a staff member who deactivates or activates a resident")
    void givenAStaffMemberSignedIn_whenDeactivatingOrActivatingAResident_thenTheyAreRefusedAndNothingChanges(
            boolean active) {
        // given
        var jane = add(aValidResident());
        residents.setResidentActive(jane.id(), !active);
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> residents.setResidentActive(jane.id(), active));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(theAccountOf(jane).active()).isEqualTo(!active);
    }

    // R4: Update a resident

    @Test
    @DisplayName("R4.1 — lists an updated resident with their new details, the email in lower case")
    void givenAResident_whenUpdatingAllTheirDetails_thenTheyAreListedWithTheNewDetails() {
        // given
        var jane = add(aValidResident());

        // when
        residents.updateResident(theChangesFor(jane)
                .with("name", "Jane Doe")
                .with("email", "Jane.Doe@Example.com")
                .with("flatNumber", "B-202")
                .with("mobile", "+919123456780")
                .with("permanentAddress", "12 Gandhi Street, Chennai")
                .command());

        // then
        assertThat(residents.findResidents()).singleElement().satisfies(resident -> {
            assertThat(resident.name()).isEqualTo("Jane Doe");
            assertThat(resident.email()).isEqualTo("jane.doe@example.com");
            assertThat(resident.flatNumber()).isEqualTo("B-202");
            assertThat(resident.mobile()).isEqualTo("+919123456780");
            assertThat(resident.permanentAddress()).isEqualTo("12 Gandhi Street, Chennai");
        });
    }

    @Test
    @DisplayName("R4.2 — stores an updated resident's flat number, mobile and permanent address trimmed")
    void givenProfileValuesWithSurroundingSpaces_whenUpdatingAResident_thenTheyAreStoredTrimmed() {
        // given
        var jane = add(aValidResident());

        // when
        residents.updateResident(theChangesFor(jane)
                .with("flatNumber", " B-202 ")
                .with("mobile", " 9123456780 ")
                .with("permanentAddress", "  12 Gandhi Street, Chennai ")
                .command());

        // then
        assertThat(residents.getResident(jane.id())).satisfies(resident -> {
            assertThat(resident.flatNumber()).isEqualTo("B-202");
            assertThat(resident.mobile()).isEqualTo("9123456780");
            assertThat(resident.permanentAddress()).isEqualTo("12 Gandhi Street, Chennai");
        });
    }

    @Test
    @DisplayName("R4.3 — stores a resident updated with a blank permanent address without one")
    void givenAResidentWithAPermanentAddress_whenUpdatingThemWithABlankOne_thenTheyHaveNone() {
        // given
        var jane = add(aValidResident().with("permanentAddress", "21 Marine Drive, Kochi"));

        // when
        residents.updateResident(
                theChangesFor(jane).with("permanentAddress", "   ").command());

        // then
        assertThat(residents.getResident(jane.id()).permanentAddress()).isNull();
    }

    @Test
    @DisplayName("R4.4 — keeps an updated resident's password")
    void givenAResident_whenUpdatingTheirEmail_thenTheySignInWithTheNewEmailAndTheirOldPassword() {
        // given
        var jane = add(aValidResident().with("password", "secret123"));

        // when
        residents.updateResident(
                theChangesFor(jane).with("email", "jane.doe@example.com").command());

        // then
        TestSecurityContextHolder.clearContext();
        assertThat(signIn("jane.doe@example.com", "secret123")).hasRedirectedUrl("/home");
    }

    @Test
    @DisplayName("R4.5 — accepts a resident's own email in another case")
    void givenAResident_whenUpdatingThemWithTheirOwnEmailInUpperCase_thenTheUpdateIsAccepted() {
        // given
        var jane = add(aValidResident().with("email", "jane@example.com"));

        // when
        residents.updateResident(theChangesFor(jane)
                .with("name", "Jane Doe")
                .with("email", "JANE@EXAMPLE.COM")
                .command());

        // then
        assertThat(residents.getResident(jane.id())).satisfies(resident -> {
            assertThat(resident.name()).isEqualTo("Jane Doe");
            assertThat(resident.email()).isEqualTo("jane@example.com");
        });
    }

    @Test
    @DisplayName("R4.6 — stores an inactive resident's new details and keeps them inactive")
    void givenAnInactiveResident_whenUpdatingThem_thenTheNewDetailsAreStoredAndTheyStayInactive() {
        // given
        var jane = add(aValidResident());
        residents.setResidentActive(jane.id(), false);

        // when
        residents.updateResident(theChangesFor(jane).with("flatNumber", "B-202").command());

        // then
        assertThat(residents.getResident(jane.id())).satisfies(resident -> {
            assertThat(resident.flatNumber()).isEqualTo("B-202");
            assertThat(resident.active()).isFalse();
        });
    }

    @ParameterizedTest(name = "{0}: \"{1}\" times {2}")
    @CsvSource({
        "name, ' ', 1",
        "email, ' ', 1",
        "flatNumber, ' ', 1",
        "mobile, ' ', 1",
        "email, not-an-email, 1",
        "mobile, 12ab, 1",
        "mobile, 9, 16",
        "name, x, 101",
        "flatNumber, x, 21",
        "permanentAddress, x, 501"
    })
    @DisplayName("R4.7 — rejects an update that breaks a rule for adding a resident")
    void givenAValueThatBreaksARule_whenUpdatingAResident_thenTheUpdateIsRejectedForThatValue(
            String value, String part, int times) {
        // given
        var jane = add(aValidResident());
        var changes = theChangesFor(jane).with(value, part.repeat(times));

        // when
        var rejection = catchThrowable(() -> residents.updateResident(changes.command()));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(value);
        assertThat(residents.getResident(jane.id())).isEqualTo(jane);
    }

    @Test
    @DisplayName("R4.8 — rejects an update to an email another user already has, ignoring case")
    void givenTheAdministratorsEmailInUpperCase_whenUpdatingAResident_thenTheUpdateIsRejected() {
        // given
        var jane = add(aValidResident());
        var changes = theChangesFor(jane).with("flatNumber", "B-202").with("email", "ADMIN@gmail.com");

        // when
        var rejection = catchThrowable(() -> residents.updateResident(changes.command()));

        // then
        assertThat(rejection).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(residents.getResident(jane.id())).isEqualTo(jane);
    }

    @Test
    @DisplayName("R4.9 — reports that the resident was not found when updating a staff member, and changes nothing")
    void givenAStaffMembersId_whenUpdatingAResident_thenNotFoundIsReportedAndTheStaffMemberIsUnchanged() {
        // given
        var anita = aStaffMembersId();
        var changes = new UpdateResidentCmd(anita, "Jane Doe", "jane@example.com", "A-101", "9876543210", null);

        // when
        var report = catchThrowable(() -> residents.updateResident(changes));

        // then
        assertThat(report).isInstanceOf(ResidentNotFoundException.class);
        assertThat(account(anita).name()).isEqualTo("Anita Staff");
        assertThat(account(anita).email()).isEqualTo("anita@example.com");
    }

    @Test
    @DisplayName("R4.9 — reports that the resident was not found when updating an unknown id")
    void givenAnUnknownId_whenUpdatingAResident_thenNotFoundIsReported() {
        // given
        var changes = new UpdateResidentCmd(9999L, "Jane Doe", "jane@example.com", "A-101", "9876543210", null);

        // when
        var report = catchThrowable(() -> residents.updateResident(changes));

        // then
        assertThat(report).isInstanceOf(ResidentNotFoundException.class);
    }

    // R5: Deactivate and activate a resident

    @Test
    @DisplayName("R5.1 — lists a deactivated resident as inactive and refuses them sign-in")
    void givenAnActiveResident_whenDeactivatingThem_thenTheyAreInactiveAndCannotSignIn() {
        // given
        var jane = add(aValidResident().with("email", "jane@example.com").with("password", "secret123"));

        // when
        residents.setResidentActive(jane.id(), false);

        // then
        assertThat(residents.findResidents()).extracting(Resident::active).containsExactly(false);
        TestSecurityContextHolder.clearContext();
        assertThat(signIn("jane@example.com", "secret123")).hasRedirectedUrl("/login?error");
    }

    @Test
    @DisplayName("R5.2 — signs out a resident who is signed in when they are deactivated")
    void givenAResidentSignedInInTheirBrowser_whenDeactivatingThem_thenTheirNextRequestIsAVisitors() {
        // given
        var jane = add(aValidResident().with("email", "jane@example.com").with("password", "secret123"));
        var janesBrowser = theSessionOf("jane@example.com", "secret123");

        // when
        residents.setResidentActive(jane.id(), false);

        // then
        TestSecurityContextHolder.clearContext();
        assertThat(mvc.get().uri("/home").session(janesBrowser)).hasRedirectedUrl("/login");
        assertThat(janesBrowser.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("R5.2 — keeps the other residents signed in")
    void givenTwoResidentsSignedIn_whenDeactivatingOne_thenTheOtherStaysSignedIn() {
        // given
        var jane = add(aValidResident().with("email", "jane@example.com"));
        add(aValidResident().with("email", "arjun@example.com").with("password", "secret123"));
        var arjunsBrowser = theSessionOf("arjun@example.com", "secret123");

        // when
        residents.setResidentActive(jane.id(), false);

        // then
        TestSecurityContextHolder.clearContext();
        assertThat(mvc.get().uri("/home").session(arjunsBrowser)).hasStatusOk();
    }

    @Test
    @DisplayName("R5.3 — refuses a deactivated resident through an AI client")
    void givenAResident_whenDeactivatingThem_thenTheirAiClientIsRefused() {
        // given
        var jane = add(aValidResident().with("email", "jane@example.com").with("password", "secret123"));

        // when
        residents.setResidentActive(jane.id(), false);

        // then
        TestSecurityContextHolder.clearContext();
        assertThat(mvc.post().uri("/mcp").with(httpBasic("jane@example.com", "secret123")))
                .hasStatus(401);
    }

    @Test
    @DisplayName("R5.4 — changes nothing when an inactive resident is deactivated again")
    void givenAnInactiveResident_whenDeactivatingThemAgain_thenNothingChanges() {
        // given
        var jane = add(aValidResident());
        residents.setResidentActive(jane.id(), false);
        var before = residents.getResident(jane.id());

        // when
        residents.setResidentActive(jane.id(), false);

        // then
        assertThat(before.active()).isFalse();
        assertThat(residents.getResident(jane.id())).isEqualTo(before);
    }

    @Test
    @DisplayName("R5.5 — lists an activated resident as active and lets them sign in with their email and password")
    void givenAnInactiveResident_whenActivatingThem_thenTheyAreActiveAndCanSignIn() {
        // given
        var jane = add(aValidResident().with("email", "jane@example.com").with("password", "secret123"));
        residents.setResidentActive(jane.id(), false);

        // when
        residents.setResidentActive(jane.id(), true);

        // then
        assertThat(residents.findResidents()).extracting(Resident::active).containsExactly(true);
        TestSecurityContextHolder.clearContext();
        assertThat(signIn("jane@example.com", "secret123")).hasRedirectedUrl("/home");
    }

    @ParameterizedTest(name = "active: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("R5.6 — reports that the resident was not found for a staff member's id, and changes nothing")
    void givenAStaffMembersId_whenDeactivatingOrActivatingAResident_thenNotFoundIsReportedAndNothingChanges(
            boolean active) {
        // given
        var anita = aStaffMembersId();
        setAccountActive(anita, !active);

        // when
        var report = catchThrowable(() -> residents.setResidentActive(anita, active));

        // then
        assertThat(report).isInstanceOf(ResidentNotFoundException.class);
        assertThat(account(anita).active()).isEqualTo(!active);
    }

    // The vocabulary the tests above are written in

    /** A resident that meets every rule; {@link NewResident#with} changes one value. */
    static NewResident aValidResident() {
        return new NewResident();
    }

    static final class NewResident {
        String name = "Jane Resident";
        String email = "jane@example.com";
        String password = "secret123";
        String flatNumber = "A-101";
        String mobile = "9876543210";
        String permanentAddress = "21 Marine Drive, Kochi";

        NewResident with(String value, String to) {
            switch (value) {
                case "name" -> name = to;
                case "email" -> email = to;
                case "password" -> password = to;
                case "flatNumber" -> flatNumber = to;
                case "mobile" -> mobile = to;
                case "permanentAddress" -> permanentAddress = to;
                default -> throw new IllegalArgumentException("A resident has no " + value);
            }
            return this;
        }

        CreateResidentCmd command() {
            return new CreateResidentCmd(name, email, password, flatNumber, mobile, permanentAddress);
        }
    }

    /** The resident's details as they were read, as changes; {@link Changes#with} alters one. */
    static Changes theChangesFor(Resident resident) {
        return new Changes(resident);
    }

    static final class Changes {
        final Long id;
        String name;
        String email;
        String flatNumber;
        String mobile;
        String permanentAddress;

        Changes(Resident resident) {
            id = resident.id();
            name = resident.name();
            email = resident.email();
            flatNumber = resident.flatNumber();
            mobile = resident.mobile();
            permanentAddress = resident.permanentAddress();
        }

        Changes with(String value, String to) {
            switch (value) {
                case "name" -> name = to;
                case "email" -> email = to;
                case "flatNumber" -> flatNumber = to;
                case "mobile" -> mobile = to;
                case "permanentAddress" -> permanentAddress = to;
                default -> throw new IllegalArgumentException("A resident has no " + value);
            }
            return this;
        }

        UpdateResidentCmd command() {
            return new UpdateResidentCmd(id, name, email, flatNumber, mobile, permanentAddress);
        }
    }

    Resident add(NewResident newResident) {
        residents.createResident(newResident.command());
        return residents.findResidents().stream()
                .filter(resident -> resident.email().equals(newResident.email.toLowerCase()))
                .findFirst()
                .orElseThrow();
    }

    /** The id of a staff member, Anita, whom the residents component must not touch. */
    Long aStaffMembersId() {
        return tx.execute(status ->
                users.createUser(new CreateUserCmd("Anita Staff", "anita@example.com", "secret123", Role.ROLE_STAFF)));
    }

    UserAccount account(Long id) {
        return users.findById(id).orElseThrow();
    }

    UserAccount theAccountOf(Resident resident) {
        return account(resident.id());
    }

    /** Signs in as the sign-in form does. */
    MockMvcTester.MockMvcRequestBuilder signIn(String email, String password) {
        return mvc.post().uri("/login").with(csrf()).param("username", email).param("password", password);
    }

    /** The session of a browser someone signed in with; whoever is signed in for the test stays so. */
    MockHttpSession theSessionOf(String email, String password) {
        var signedIn = TestSecurityContextHolder.getContext();
        TestSecurityContextHolder.clearContext();
        var session = (MockHttpSession)
                signIn(email, password).exchange().getRequest().getSession();
        assertThat(mvc.get().uri("/home").session(session)).hasStatusOk();
        TestSecurityContextHolder.setContext(signedIn);
        return session;
    }

    /** The values a rejection names, as the command's component names. */
    static List<String> rejectedValues(Throwable rejection) {
        assertThat(rejection).isInstanceOf(ConstraintViolationException.class);
        return ((ConstraintViolationException) rejection)
                .getConstraintViolations().stream()
                        .map(ResidentsTests::valueOf)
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

    /** Every account with the resident role, whatever the component lists (and whoever is signed in). */
    List<String> accountsWithTheResidentRole() {
        return users.findUsersByRole(Role.ROLE_USER).stream()
                .map(UserAccount::email)
                .toList();
    }

    void deactivateTheAccountOf(String email) {
        var account = users.findUsersByRole(Role.ROLE_USER).stream()
                .filter(user -> user.email().equals(email))
                .findFirst()
                .orElseThrow();
        setAccountActive(account.id(), false);
    }

    void setAccountActive(Long id, boolean active) {
        // UserAccounts is control: it runs in its caller's transaction
        tx.executeWithoutResult(status -> users.setActive(id, active));
    }

    static void signInAsStaffMember() {
        signInAs(new SecurityUser(99L, "Anita Staff", "anita.staff@example.com", "secret", Role.ROLE_STAFF));
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
