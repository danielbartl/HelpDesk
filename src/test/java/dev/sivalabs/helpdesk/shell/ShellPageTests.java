package dev.sivalabs.helpdesk.shell;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.BrowserLikeWicketTester;
import dev.sivalabs.helpdesk.categories.boundary.CategoriesPage;
import dev.sivalabs.helpdesk.home.boundary.HomePage;
import dev.sivalabs.helpdesk.shell.boundary.LoginPage;
import dev.sivalabs.helpdesk.users.Role;
import dev.sivalabs.helpdesk.users.SecurityUser;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.jdbc.Sql;

/**
 * The shell's layout and sign-in page as the pages render them, in the whole application. What goes through the
 * servlet container, signing in and the error pages, is in {@link SignInAndErrorPagesTests}.
 *
 * <p>Every test starts with the seeded categories. Nobody is signed in until the test's given says who opens the page.
 */
@Sql("/test-data.sql")
class ShellPageTests extends BaseIT {
    static final SecurityUser ADMIN = new SecurityUser(1L, "Administrator", "admin@gmail.com", "x", Role.ROLE_ADMIN);
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);

    @Autowired
    ApplicationContext applicationContext;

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

    // R1: Layout and navigation

    @Test
    @DisplayName("R1.1 — offers every signed-in user Home and Assistant")
    void givenRaviIsSignedIn_whenHeOpensAPage_thenTheNavigationOffersHomeAndAssistant() {
        // given
        signInAs(RAVI);

        // when
        tester.startPage(HomePage.class);

        // then
        assertThat(navigation()).contains("Home", "Assistant");
    }

    @Test
    @DisplayName("R1.2 — offers a resident My Tickets and New Ticket, and no administration")
    void givenPriyaIsAResident_whenSheOpensAPage_thenTheNavigationOffersHerTicketsAndANewOne() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(HomePage.class);

        // then
        assertThat(navigation()).containsExactly("Platform", "Home", "My Tickets", "New Ticket", "Assistant");
    }

    @Test
    @DisplayName("R1.3 — offers staff Assigned to Me, and neither new tickets nor administration")
    void givenRaviIsStaff_whenHeOpensAPage_thenTheNavigationOffersHisAssignedTickets() {
        // given
        signInAs(RAVI);

        // when
        tester.startPage(HomePage.class);

        // then
        assertThat(navigation()).containsExactly("Platform", "Home", "Assigned to Me", "Assistant");
    }

    @Test
    @DisplayName("R1.4 — offers the administrator all tickets, new tickets and the administration pages")
    void givenTheAdministrator_whenTheyOpenAPage_thenTheNavigationOffersAllTicketsAndAdministration() {
        // given
        signInAs(ADMIN);

        // when
        tester.startPage(HomePage.class);

        // then
        assertThat(navigation())
                .containsExactly(
                        "Platform",
                        "Home",
                        "All Tickets",
                        "New Ticket",
                        "Assistant",
                        "Administration",
                        "Analytics",
                        "Categories",
                        "Residents",
                        "Staff");
    }

    @Test
    @DisplayName("R1.5 — shows the page's title as heading, in the tab and in the breadcrumb, and marks its entry")
    void givenTheAdministrator_whenTheyOpenTheCategories_thenTheTitleBreadcrumbAndCurrentEntrySayCategories() {
        // given
        signInAs(ADMIN);

        // when
        tester.startPage(CategoriesPage.class);

        // then
        assertThat(tester.getLastResponseAsString())
                .contains("<title>Categories - HelpDesk</title>")
                .contains("<h1>Categories</h1>")
                .containsPattern("class=\"sw-breadcrumb-link\"><span>Home</span>")
                .contains("<span class=\"sw-breadcrumb-page\" aria-current=\"page\">Categories</span>")
                .containsPattern("href=\"[^\"]*/admin/categories\" aria-current=\"page\"");
    }

    @Test
    @DisplayName("R1.6 — shows the user's name and email in the account menu, which signs them out")
    void givenPriyaIsSignedIn_whenSheOpensAPage_thenTheAccountMenuShowsHerAndSignsOut() {
        // given
        signInAs(PRIYA);

        // when
        tester.startPage(HomePage.class);

        // then
        tester.assertContains("Priya Nair");
        tester.assertContains("priya@example.com");
        tester.assertContains("action=\"[^\"]*/logout\"");
    }

    @Test
    @DisplayName("R1.7 — shows the message the last action left")
    void givenAnActionLeftAMessage_whenTheNextPageOpens_thenItShowsTheMessage() {
        // given
        signInAs(ADMIN);
        tester.getSession().success("Category saved");

        // when
        tester.startPage(HomePage.class);

        // then
        tester.assertContains("Category saved");
    }

    // R2: Signing in

    @Test
    @DisplayName("R2.2 — says the email or password was wrong")
    void givenASignInWasRefused_whenTheSignInPageComesBack_thenItSaysTheEmailOrPasswordWasWrong() {
        // given
        var refused = new PageParameters().set("error", "");

        // when
        tester.startPage(LoginPage.class, refused);

        // then
        tester.assertContains("Invalid email or password.");
    }

    @Test
    @DisplayName("R2.4 — confirms a sign-out")
    void givenTheSignInPageConfirmsASignOut_whenItOpens_thenItSaysTheUserWasLoggedOut() {
        // given
        var signedOut = new PageParameters().set("logout", "");

        // when
        tester.startPage(LoginPage.class, signedOut);

        // then
        tester.assertContains("You have been logged out.");
        tester.assertContainsNot("Invalid email or password.");
    }

    /** The sidebar's groups and entries, in order. */
    List<String> navigation() {
        var page = tester.getLastResponseAsString();
        var sidebar = page.substring(page.indexOf("<nav"), page.indexOf("</nav>", page.indexOf("<nav")));
        return Pattern.compile("<span id=\"label\\w+\">([^<]+)<|sw-sidebar-menu-button-label\">([^<]+)<")
                .matcher(sidebar)
                .results()
                .map(match -> match.group(1) != null ? match.group(1) : match.group(2))
                .toList();
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
