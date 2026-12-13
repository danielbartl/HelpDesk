package dev.sivalabs.helpdesk.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.BrowserLikeWicketTester;
import dev.sivalabs.helpdesk.home.boundary.HomePage;
import dev.sivalabs.helpdesk.home.boundary.LandingPage;
import dev.sivalabs.helpdesk.home.control.ShortcutService;
import dev.sivalabs.helpdesk.home.entity.Shortcut;
import dev.sivalabs.helpdesk.users.Role;
import dev.sivalabs.helpdesk.users.SecurityUser;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.test.context.TestSecurityContextHolder;

/**
 * The home slice's requirements (see its {@code package-info.java}): the landing page visitors see and the home page
 * with each role's shortcuts.
 *
 * <p>Nobody is signed in until the test's given says who opens the page.
 */
class HomeTests extends BaseIT {
    static final SecurityUser ADMIN = new SecurityUser(1L, "Administrator", "admin@gmail.com", "x", Role.ROLE_ADMIN);
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);

    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    ShortcutService shortcuts;

    WicketTester tester;

    @BeforeEach
    void openABrowser() {
        tester = new BrowserLikeWicketTester(applicationContext);
    }

    @AfterEach
    void closeTheBrowser() {
        tester.destroy();
        TestSecurityContextHolder.clearContext();
    }

    // R1: The landing page

    @Test
    @DisplayName("R1.1 — shows visitors what HelpDesk does and a way to sign in")
    void givenAVisitor_whenTheyOpenTheApplicationsAddress_thenTheyLearnWhatItDoesAndCanSignIn() {
        // given
        TestSecurityContextHolder.clearContext();

        // when
        tester.startPage(LandingPage.class);

        // then
        tester.assertRenderedPage(LandingPage.class);
        tester.assertContains("Customer support, in one place");
        tester.assertContains("Raise tickets");
        tester.assertContains("href=\"login\"[^>]*data-size=\"lg\"");
    }

    @Test
    @DisplayName("R1.2 — takes a signed-in user from the landing page to their home page")
    void givenPriyaIsSignedIn_whenSheOpensTheApplicationsAddress_thenSheIsOnHerHomePage() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(LandingPage.class);

        // then
        tester.assertRenderedPage(HomePage.class);
    }

    // R2: The home page

    @Test
    @DisplayName("R2.1 — welcomes the user by their name")
    void givenPriyaIsSignedIn_whenSheOpensHerHomePage_thenSheIsWelcomedByName() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(HomePage.class);

        // then
        tester.assertContains("Welcome back, Priya Nair.");
    }

    @Test
    @DisplayName("R2.1 — welcomes a user whose account has no name by the name they signed in with")
    void givenAUserWithoutAnAccountName_whenTheyOpenTheHomePage_thenTheyAreWelcomedByTheirSignInName() {
        // given
        TestSecurityContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "siva@gmail.com", null, AuthorityUtils.createAuthorityList("ROLE_USER")));

        // when
        tester.startPage(HomePage.class);

        // then
        tester.assertContains("Welcome back, siva@gmail.com.");
    }

    @Test
    @DisplayName("R2.2 — offers a resident the shortcuts to report and follow their issues")
    void givenPriyaIsAResident_whenHerShortcutsAreListed_thenTheyAreAboutReportingAndFollowingHerTickets() {
        // given
        var resident = PRIYA;

        // when
        var offered = shortcuts.shortcutsFor(resident);

        // then
        assertThat(offered)
                .extracting(Shortcut::title, Shortcut::path)
                .containsExactly(
                        tuple("Report an issue", "/tickets/new"),
                        tuple("My tickets", "/tickets/mine"),
                        tuple("Being worked on", "/tickets/mine?status=IN_PROGRESS"),
                        tuple("Resolved", "/tickets/mine?status=RESOLVED"));
    }

    @Test
    @DisplayName("R2.3 — offers staff the shortcuts to their queue")
    void givenRaviIsStaff_whenHisShortcutsAreListed_thenTheyAreAboutHisAssignedTickets() {
        // given
        var staff = RAVI;

        // when
        var offered = shortcuts.shortcutsFor(staff);

        // then
        assertThat(offered)
                .extracting(Shortcut::title, Shortcut::path)
                .containsExactly(
                        tuple("Ready to start", "/tickets/assigned?status=OPEN"),
                        tuple("In progress", "/tickets/assigned?status=IN_PROGRESS"),
                        tuple("All my assignments", "/tickets/assigned"));
    }

    @Test
    @DisplayName("R2.4 — offers the administrator the shortcuts to triage and manage")
    void givenTheAdministrator_whenTheirShortcutsAreListed_thenTheyAreAboutTriageAndManagement() {
        // given
        var admin = ADMIN;

        // when
        var offered = shortcuts.shortcutsFor(admin);

        // then
        assertThat(offered)
                .extracting(Shortcut::title, Shortcut::path)
                .containsExactly(
                        tuple("Unassigned tickets", "/tickets?assignee=none"),
                        tuple("Critical and open", "/tickets?status=OPEN&priority=CRITICAL"),
                        tuple("All tickets", "/tickets"),
                        tuple("New ticket", "/tickets/new"),
                        tuple("Analytics", "/admin/analytics"),
                        tuple("Add staff member", "/admin/staff/new"),
                        tuple("Add resident", "/admin/residents/new"));
    }

    @Test
    @DisplayName("R2.4 — links each shortcut to its page")
    void givenTheAdministrator_whenTheyOpenTheirHomePage_thenTheShortcutsLinkToTheirPages() {
        // given
        signInAs(ADMIN);

        // when
        tester.startPage(HomePage.class);

        // then
        tester.assertContains("Shortcuts");
        tester.assertContains("class=\"shortcut\" href=\"tickets\\?assignee=none\"");
        tester.assertContains("class=\"shortcut\" href=\"tickets\\?status=OPEN&amp;priority=CRITICAL\"");
        tester.assertContains("class=\"shortcut\" href=\"admin/residents/new\"");
    }

    @Test
    @DisplayName("R2.5 — offers no shortcut to a user AccessPolicy lets open none of their pages")
    void givenAUserWithoutAHelpDeskAccount_whenTheyOpenTheHomePage_thenThereAreNoShortcuts() {
        // given
        TestSecurityContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "siva@gmail.com", null, AuthorityUtils.createAuthorityList("ROLE_USER")));

        // when
        tester.startPage(HomePage.class);

        // then
        tester.assertContainsNot("Shortcuts");
        assertThat(shortcuts.shortcutsFor("siva@gmail.com")).isEmpty();
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
