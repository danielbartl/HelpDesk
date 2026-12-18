package dev.sivalabs.helpdesk.residents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.residents.boundary.Residents;
import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;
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
    @ValueSource(strings = {"/admin/residents", "/admin/residents/new"})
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
        // UserAccounts is control: it runs in its caller's transaction
        tx.executeWithoutResult(status -> users.setActive(account.id(), false));
    }

    static void signInAsStaffMember() {
        signInAs(new SecurityUser(99L, "Anita Staff", "anita.staff@example.com", "secret", Role.ROLE_STAFF));
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
