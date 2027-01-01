package dev.sivalabs.helpdesk.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.users.control.AuthUtils;
import dev.sivalabs.helpdesk.users.control.CreateUserCmd;
import dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.control.UserNotFoundException;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import dev.sivalabs.helpdesk.users.entity.UserAccount;
import dev.sivalabs.helpdesk.users.entity.UserContact;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The users component's requirements (see its {@code package-info.java}), one or more tests each; who may do what (R6)
 * is in {@link AccessPolicyTests}.
 *
 * <p>Every test starts with one account, the administrator's, and with nobody signed in.
 */
@Sql("/test-data.sql")
@ExtendWith(OutputCaptureExtension.class)
class UsersTests extends BaseIT {
    static final String PASSWORD = "secret123";

    @Autowired
    UserAccounts users;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PasswordEncoder passwordEncoder;

    // R1: Sign in

    @ParameterizedTest
    @ValueSource(strings = {"jane@example.com", "JANE@Example.com"})
    @DisplayName("R1.1 — accepts the email, in any case, and password of an active account")
    void givenAnActiveAccount_whenSigningInWithItsEmailAndPassword_thenThePersonIsSignedIn(String email) {
        // given
        create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        var response = signIn(email, PASSWORD);

        // then
        assertThat(response).hasRedirectedUrl("/home");
    }

    @ParameterizedTest(name = "{0} with {1}")
    @CsvSource({"jane@example.com, wrong-password", "nobody@example.com, secret123"})
    @DisplayName("R1.2 — refuses a wrong password and an unknown email")
    void givenAnAccount_whenSigningInWithAWrongEmailOrPassword_thenTheSignInIsRefused(String email, String password) {
        // given
        create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        var response = signIn(email, password);

        // then
        assertThat(response).hasRedirectedUrl("/login?error");
    }

    @Test
    @DisplayName("R1.3 — refuses a deactivated account in the same way as a wrong password")
    void givenADeactivatedAccount_whenSigningInWithItsPassword_thenTheSignInIsRefusedAsForAWrongPassword() {
        // given
        deactivate(create("Jane Doe", "jane@example.com", Role.ROLE_USER));

        // when
        var response = signIn("jane@example.com", PASSWORD);

        // then
        assertThat(response).hasRedirectedUrl("/login?error");
    }

    @Test
    @DisplayName("R1.4 — accepts an AI client that sends the email and password of an active account")
    void givenAnActiveAccount_whenItsAiClientSendsARequest_thenTheRequestIsAnswered() {
        // given
        create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        var response = requestOfAnAiClient("jane@example.com", PASSWORD);

        // then
        assertThat(response).hasStatusOk();
    }

    @ParameterizedTest(name = "{0} with {1}")
    @CsvSource({"jane@example.com, wrong-password", "nobody@example.com, secret123"})
    @DisplayName("R1.4 — refuses an AI client that sends a wrong password or an unknown email")
    void givenAnAccount_whenAnAiClientSendsAWrongEmailOrPassword_thenTheRequestIsRefused(
            String email, String password) {
        // given
        create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        var response = requestOfAnAiClient(email, password);

        // then
        assertThat(response).hasStatus(401);
    }

    @Test
    @DisplayName("R1.4 — refuses the next request of an AI client whose account was deactivated")
    void givenAnAiClientThatWasAccepted_whenItSendsARequestAfterTheDeactivation_thenTheRequestIsRefused() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        assertThat(requestOfAnAiClient("jane@example.com", PASSWORD)).hasStatusOk();
        deactivate(jane);

        // when
        var response = requestOfAnAiClient("jane@example.com", PASSWORD);

        // then
        assertThat(response).hasStatus(401);
    }

    @Test
    @DisplayName("R1.5 — logs a sign-in by the user's id, without the email or password")
    void givenAnAccount_whenSigningIn_thenTheLogHasTheIdButNeitherTheEmailNorThePassword(CapturedOutput log) {
        // given
        var jane = create("Jane Doe", "jane.private@example.com", Role.ROLE_USER);

        // when
        var logged = whatIsLogged(log, signIn("jane.private@example.com", PASSWORD));

        // then
        assertThat(logged)
                .contains("User " + jane + " (ROLE_USER) signed in")
                .doesNotContainIgnoringCase("jane.private@example.com")
                .doesNotContain(PASSWORD);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"jane.private@example.com", "nobody.private@example.com"})
    @DisplayName("R1.5 — logs a failed sign-in without the email or password that was typed")
    void givenAnAccount_whenASignInFails_thenTheLogHasNeitherTheEmailNorThePassword(String email, CapturedOutput log) {
        // given
        create("Jane Doe", "jane.private@example.com", Role.ROLE_USER);

        // when
        var logged = whatIsLogged(log, signIn(email, "mistyped-password"));

        // then
        assertThat(logged)
                .contains("Failed sign-in attempt")
                .doesNotContainIgnoringCase(email)
                .doesNotContain("mistyped-password");
    }

    @Test
    @DisplayName("R1.5 — logs a sign-out by the user's id, without the email")
    void givenASignedInUser_whenTheySignOut_thenTheLogHasTheIdButNotTheEmail(CapturedOutput log) {
        // given
        var jane = create("Jane Doe", "jane.private@example.com", Role.ROLE_USER);
        var janesBrowser = theSessionOf("jane.private@example.com");

        // when
        var logged = whatIsLogged(log, mvc.post().uri("/logout").with(csrf()).session(janesBrowser));

        // then
        assertThat(logged)
                .contains("User " + jane + " signed out")
                .doesNotContainIgnoringCase("jane.private@example.com");
    }

    // R2: Sign out a deactivated account

    @ParameterizedTest
    @EnumSource(Role.class)
    @DisplayName("R2.1 — ends the session of a user whose account is deactivated, whatever their role")
    void givenASignedInUser_whenTheirAccountIsDeactivated_thenTheirNextRequestIsAVisitors(Role role) {
        // given
        var jane = create("Jane Doe", "jane@example.com", role);
        var janesBrowser = theSessionOf("jane@example.com");

        // when
        deactivate(jane);

        // then
        assertThat(mvc.get().uri("/home").session(janesBrowser)).hasRedirectedUrl("/login");
        assertThat(janesBrowser.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("R2.2 — keeps the other users signed in")
    void givenTwoSignedInUsers_whenOneIsDeactivated_thenTheOtherStaysSignedIn() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        create("Arjun Rao", "arjun@example.com", Role.ROLE_USER);
        var arjunsBrowser = theSessionOf("arjun@example.com");

        // when
        deactivate(jane);

        // then
        assertThat(mvc.get().uri("/home").session(arjunsBrowser)).hasStatusOk();
    }

    @Test
    @DisplayName("R2.3 — keeps a user signed in who is activated again before their next request")
    void givenASignedInUserWhoWasDeactivated_whenTheyAreActivatedBeforeTheirNextRequest_thenTheyStaySignedIn() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        var janesBrowser = theSessionOf("jane@example.com");
        deactivate(jane);

        // when
        activate(jane);

        // then
        assertThat(mvc.get().uri("/home").session(janesBrowser)).hasStatusOk();
    }

    // R3: Keep the accounts

    @ParameterizedTest
    @EnumSource(Role.class)
    @DisplayName("R3.1 — stores a new account as active, with its role, its name trimmed and its email plain")
    void givenANameAndEmailWithSpacesAround_whenCreatingAnAccount_thenItIsActiveWithItsRoleAndBothTrimmed(Role role) {
        // given
        var account = new CreateUserCmd("  Jane Doe ", "  Jane@Example.COM ", PASSWORD, role);

        // when
        var id = tx.execute(_ -> users.createUser(account));

        // then
        assertThat(account(id)).satisfies(stored -> {
            assertThat(stored.name()).isEqualTo("Jane Doe");
            assertThat(stored.email()).isEqualTo("jane@example.com");
            assertThat(stored.role()).isEqualTo(role);
            assertThat(stored.active()).isTrue();
        });
    }

    @Test
    @DisplayName("R3.2 — stores a hash of the password, not the password")
    void givenAPassword_whenCreatingAnAccount_thenOnlyItsHashIsStored() {
        // given
        var account = new CreateUserCmd("Jane Doe", "jane@example.com", PASSWORD, Role.ROLE_USER);

        // when
        var id = tx.execute(_ -> users.createUser(account));

        // then
        var stored = jdbcTemplate.queryForObject("select password from users where id = ?", String.class, id);
        assertThat(stored).doesNotContain(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, stored)).isTrue();
    }

    @Test
    @DisplayName("R3.3 — refuses a second account with the same email, ignoring case and role")
    void givenAStaffMembersAccount_whenCreatingAResidentsWithTheSameEmailInCapitals_thenItIsRefused() {
        // given
        create("Jane Doe", "jane@example.com", Role.ROLE_STAFF);
        var second = new CreateUserCmd("Jane Roe", "JANE@EXAMPLE.COM", PASSWORD, Role.ROLE_USER);

        // when
        var refusal = catchThrowable(() -> tx.executeWithoutResult(_ -> users.createUser(second)));

        // then
        assertThat(refusal).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(users.findUsersByRole(Role.ROLE_USER)).isEmpty();
    }

    @Test
    @DisplayName("R3.4 — stores a changed name and email trimmed, and the email in lower case")
    void givenAnAccount_whenChangingItsNameAndEmail_thenBothAreStoredTrimmedAndTheEmailInLowerCase() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        change(jane, "  Jane Roe ", " Jane.Roe@Example.COM ");

        // then
        assertThat(account(jane).name()).isEqualTo("Jane Roe");
        assertThat(account(jane).email()).isEqualTo("jane.roe@example.com");
    }

    @Test
    @DisplayName("R3.5 — accepts an account's own email in another case")
    void givenAnAccount_whenChangingItWithItsOwnEmailInCapitals_thenTheChangeIsAccepted() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        change(jane, "Jane Roe", "JANE@EXAMPLE.COM");

        // then
        assertThat(account(jane).name()).isEqualTo("Jane Roe");
        assertThat(account(jane).email()).isEqualTo("jane@example.com");
    }

    @Test
    @DisplayName("R3.6 — refuses a change to another account's email, ignoring case, and keeps the account as it was")
    void givenTwoAccounts_whenChangingOneToTheOthersEmailInCapitals_thenItIsRefusedAndNothingChanges() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        create("Arjun Rao", "arjun@example.com", Role.ROLE_STAFF);
        var before = account(jane);

        // when
        var refusal = catchThrowable(() -> change(jane, "Jane Roe", "ARJUN@EXAMPLE.COM"));

        // then
        assertThat(refusal).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(account(jane)).isEqualTo(before);
    }

    @ParameterizedTest(name = "active: {0}, set to {1}")
    @CsvSource({"true, false", "false, false", "false, true", "true, true"})
    @DisplayName("R3.7 — deactivates and activates an account, and changes nothing else")
    void givenAnAccount_whenDeactivatingOrActivatingIt_thenItIsSoAndTheRestStaysTheSame(boolean active, boolean to) {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        setActive(jane, active);
        var before = account(jane);

        // when
        setActive(jane, to);

        // then
        assertThat(account(jane))
                .isEqualTo(new UserAccount(jane, before.name(), before.email(), before.role(), to, before.createdAt()));
    }

    @ParameterizedTest
    @EnumSource(ChangeOfAnAccount.class)
    @DisplayName("R3.8 — reports that the user was not found when there is no such account")
    void givenAnIdThatIsNoAccounts_whenChangingIt_thenNotFoundIsReported(ChangeOfAnAccount change) {
        // given
        var nobodysId = 9999L;

        // when
        var report = catchThrowable(() -> change.of(nobodysId, this));

        // then
        assertThat(report).isInstanceOf(UserNotFoundException.class);
    }

    // R4: Tell about the accounts

    @Test
    @DisplayName("R4.1 — lists the accounts with a role, active and inactive, ordered by name")
    void givenAccountsOfTwoRoles_whenListingTheResidents_thenOnlyTheyAreListedByName() {
        // given
        create("Zara Khan", "zara@example.com", Role.ROLE_USER);
        deactivate(create("Arjun Rao", "arjun@example.com", Role.ROLE_USER));
        create("Ravi Kumar", "ravi@example.com", Role.ROLE_STAFF);

        // when
        var listed = users.findUsersByRole(Role.ROLE_USER);

        // then
        assertThat(listed).extracting(UserAccount::name).containsExactly("Arjun Rao", "Zara Khan");
        assertThat(listed).extracting(UserAccount::active).containsExactly(false, true);
    }

    @Test
    @DisplayName("R4.2 — tells each account's name, email and whether it is active, and leaves out unknown ids")
    void givenAnActiveAndADeactivatedAccount_whenAskingForTheirContactsAndAnUnknownOne_thenTheTwoAreTold() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        var ravi = create("Ravi Kumar", "ravi@example.com", Role.ROLE_STAFF);
        deactivate(ravi);

        // when
        var contacts = users.findContactsByIds(List.of(jane, ravi, 9999L));

        // then
        assertThat(contacts)
                .isEqualTo(Map.of(
                        jane, new UserContact(jane, "Jane Doe", "jane@example.com", true),
                        ravi, new UserContact(ravi, "Ravi Kumar", "ravi@example.com", false)));
    }

    @Test
    @DisplayName("R4.3 — tells each account's name, and leaves out unknown ids")
    void givenAnActiveAndADeactivatedAccount_whenAskingForTheirNamesAndAnUnknownOne_thenTheTwoAreTold() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        var ravi = create("Ravi Kumar", "ravi@example.com", Role.ROLE_STAFF);
        deactivate(ravi);

        // when
        var names = users.findNamesByIds(List.of(jane, ravi, 9999L));

        // then
        assertThat(names).isEqualTo(Map.of(jane, "Jane Doe", ravi, "Ravi Kumar"));
    }

    @Test
    @DisplayName("R4.4 — tells the account with an id")
    void givenAnAccount_whenAskingForItsId_thenItIsTold() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);

        // when
        var found = users.findById(jane);

        // then
        assertThat(found).map(UserAccount::email).contains("jane@example.com");
    }

    @Test
    @DisplayName("R4.4 — tells that there is no account with an id")
    void givenAnIdThatIsNoAccounts_whenAskingForIt_thenNoneIsTold() {
        // given
        var nobodysId = 9999L;

        // when
        var found = users.findById(nobodysId);

        // then
        assertThat(found).isEmpty();
    }

    // R5: Tell who is signed in

    @Test
    @DisplayName("R5.1 — tells the id of the signed-in user")
    void givenAUserIsSignedIn_whenAskingWhoItIs_thenTheirIdIsTold() {
        // given
        var jane = new SecurityUser(42L, "Jane Doe", "jane@example.com", "secret", Role.ROLE_USER);
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(jane, null, jane.getAuthorities()));

        // when
        var id = AuthUtils.getCurrentUserIdOrThrow();

        // then
        assertThat(id).isEqualTo(42L);
    }

    @Test
    @DisplayName("R5.2 — refuses access when nobody is signed in where a user is required")
    void givenNobodyIsSignedIn_whenAskingForTheUser_thenAccessIsRefused() {
        // given
        TestSecurityContextHolder.clearContext();

        // when
        var refusal = catchThrowable(AuthUtils::getCurrentUserIdOrThrow);

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R5.3 — shows a signed-in user the name they signed in with until they sign in again")
    void givenASignedInUser_whenTheirNameAndEmailAreChanged_thenTheySeeTheNewOnesAfterTheNextSignIn() {
        // given
        var jane = create("Jane Doe", "jane@example.com", Role.ROLE_USER);
        var janesBrowser = theSessionOf("jane@example.com");

        // when
        change(jane, "Jane Roe", "jane.roe@example.com");

        // then
        assertThat(mvc.get().uri("/home").session(janesBrowser))
                .bodyText()
                .contains("Jane Doe", "jane@example.com")
                .doesNotContain("Jane Roe", "jane.roe@example.com");
        assertThat(mvc.get().uri("/home").session(theSessionOf("jane.roe@example.com")))
                .bodyText()
                .contains("Jane Roe", "jane.roe@example.com");
    }

    // The vocabulary the tests above are written in

    enum ChangeOfAnAccount {
        NAME_AND_EMAIL,
        DEACTIVATE,
        ACTIVATE;

        void of(Long id, UsersTests tests) {
            switch (this) {
                case NAME_AND_EMAIL -> tests.change(id, "Jane Roe", "jane.roe@example.com");
                case DEACTIVATE -> tests.deactivate(id);
                case ACTIVATE -> tests.activate(id);
            }
        }
    }

    /** A new account with the password {@link #PASSWORD}; returns its id. */
    Long create(String name, String email, Role role) {
        return tx.execute(_ -> users.createUser(new CreateUserCmd(name, email, PASSWORD, role)));
    }

    void change(Long id, String name, String email) {
        inATransaction(accounts -> accounts.updateNameAndEmail(id, name, email));
    }

    void deactivate(Long id) {
        setActive(id, false);
    }

    void activate(Long id) {
        setActive(id, true);
    }

    void setActive(Long id, boolean active) {
        inATransaction(accounts -> accounts.setActive(id, active));
    }

    /** UserAccounts is control: it runs in its caller's transaction. */
    private void inATransaction(Consumer<UserAccounts> work) {
        tx.executeWithoutResult(_ -> work.accept(users));
    }

    UserAccount account(Long id) {
        return users.findById(id).orElseThrow();
    }

    /** Signs in as the sign-in form does. */
    MockMvcTester.MockMvcRequestBuilder signIn(String email, String password) {
        return mvc.post().uri("/login").with(csrf()).param("username", email).param("password", password);
    }

    /** What the request adds to the log, which holds the other tests' lines too. */
    static String whatIsLogged(CapturedOutput log, MockMvcTester.MockMvcRequestBuilder request) {
        var before = log.getAll().length();
        request.exchange();
        return log.getAll().substring(before);
    }

    /** The session of a browser someone signed in with. */
    MockHttpSession theSessionOf(String email) {
        var session = (MockHttpSession)
                signIn(email, PASSWORD).exchange().getRequest().getSession();
        assertThat(mvc.get().uri("/home").session(session)).hasStatusOk();
        return session;
    }

    /** An AI client's first request: it says hello, with the user's email and password. */
    MockMvcTester.MockMvcRequestBuilder requestOfAnAiClient(String email, String password) {
        return mvc.post()
                .uri("/mcp")
                .with(httpBasic(email, password))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content("""
                        {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
                          "protocolVersion": "2025-06-18", "capabilities": {},
                          "clientInfo": {"name": "a test", "version": "1"}}}
                        """);
    }
}
