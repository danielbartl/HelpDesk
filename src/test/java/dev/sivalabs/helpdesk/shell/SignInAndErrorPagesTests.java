package dev.sivalabs.helpdesk.shell;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sivalabs.helpdesk.BaseIT;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Signing in and the error pages as a browser meets them, over HTTP against the running server: Spring Security's
 * form login and the servlet container's error pages take part, which a mock request leaves out.
 *
 * <p>Every test starts with the seeded categories, no tickets, and three accounts with the password "admin": the
 * administrator, a resident, Priya, and a staff member, Ravi. Each test has its own browser, signed in to nothing.
 */
@Sql("/test-data.sql")
class SignInAndErrorPagesTests extends BaseIT {
    static final String PASSWORD = "admin";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    Browser browser;

    @BeforeEach
    void openABrowser() {
        // the seeded administrator's password is "admin": the others get the same
        tx.executeWithoutResult(s -> jdbcTemplate.update("""
                insert into users(id, email, password, name, role)
                select 900, 'priya@example.com', password, 'Priya Nair', 'ROLE_USER' from users where id = 1
                union all
                select 901, 'ravi@example.com', password, 'Ravi Kumar', 'ROLE_STAFF' from users where id = 1
                """));
        browser = new Browser("http://localhost:" + port);
    }

    // R1: Layout and navigation

    @Test
    @DisplayName("R1.6 — signs the user out to the landing page")
    void givenPriyaIsSignedIn_whenSheSignsOut_thenSheIsOnTheLandingPageAndSignedOut() {
        // given
        browser.signIn("priya@example.com", PASSWORD);
        var home = browser.open("/home");

        // when
        var signedOut = browser.post("/logout", Map.of("_csrf", csrfToken(home.body())));

        // then
        assertThat(signedOut.headers().firstValue("Location")).hasValue("/");
        assertThat(browser.open("/").body()).contains("Customer support, in one place");
        assertThat(browser.get("/home").headers().firstValue("Location"))
                .hasValueSatisfying(l -> assertThat(l).endsWith("/login"));
    }

    // R2: Signing in

    @Test
    @DisplayName("R2.1 — takes a visitor who signs in to their home page")
    void givenPriyasAccount_whenSheSignsInWithHerEmailAndPassword_thenSheIsOnHerHomePage() {
        // given
        var signInPage = browser.open("/login");

        // when
        var signedIn = browser.post(
                "/login",
                Map.of("username", "priya@example.com", "password", PASSWORD, "_csrf", csrfToken(signInPage.body())));

        // then
        assertThat(signedIn.headers().firstValue("Location"))
                .hasValueSatisfying(l -> assertThat(l).endsWith("/home"));
        assertThat(browser.open("/home").body()).contains("Welcome back, Priya Nair.");
    }

    @Test
    @DisplayName("R2.2 — refuses a wrong password and says so on the sign-in page")
    void givenPriyasAccount_whenSheSignsInWithAWrongPassword_thenTheSignInPageSaysTheEmailOrPasswordWasWrong() {
        // given
        var signInPage = browser.open("/login");

        // when
        browser.post(
                "/login",
                Map.of(
                        "username", "priya@example.com",
                        "password", "wrong",
                        "_csrf", csrfToken(signInPage.body())));

        // then
        var shown = browser.open("/login?error");
        assertThat(shown.body()).contains("Invalid email or password.");
        assertThat(browser.get("/home").statusCode()).isEqualTo(302);
    }

    @Test
    @DisplayName("R2.3 — takes a signed-in user from the sign-in page to their home page")
    void givenPriyaIsSignedIn_whenSheOpensTheSignInPage_thenSheIsSentToHerHomePage() {
        // given
        browser.signIn("priya@example.com", PASSWORD);

        // when
        var response = browser.get("/login");

        // then
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location"))
                .hasValueSatisfying(l -> assertThat(l).endsWith("home"));
    }

    @Test
    @DisplayName("R2.5 — sends someone not signed in to the sign-in page")
    void givenAVisitor_whenTheyOpenTheTickets_thenTheyAreSentToSignIn() {
        // given
        var path = "/tickets/mine";

        // when
        var response = browser.get(path);

        // then
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location"))
                .hasValueSatisfying(l -> assertThat(l).endsWith("/login"));
    }

    @Test
    @DisplayName("R2.5 — lets anyone open the landing, sign-in and error pages")
    void givenAVisitor_whenTheyOpenThePublicPages_thenEachIsShown() {
        // given
        var visitor = browser;

        // when
        var landing = visitor.open("/");
        var signIn = visitor.open("/login");
        var notFound = visitor.get("/errors/404");

        // then
        assertThat(landing.statusCode()).isEqualTo(200);
        assertThat(signIn.statusCode()).isEqualTo(200);
        assertThat(signIn.body()).contains("Welcome back");
        assertThat(notFound.statusCode()).isEqualTo(404);
    }

    // R3: Error pages

    @Test
    @DisplayName("R3.1 — answers 403 when Spring Security refuses an address")
    void givenPriyaIsAResident_whenSheOpensTheStaffAdministration_thenSheIsRefused() {
        // given
        browser.signIn("priya@example.com", PASSWORD);

        // when
        var response = browser.get("/admin/staff");

        // then
        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("403 - Access Denied").contains("Go to Homepage");
    }

    @Test
    @DisplayName("R3.1 — answers 403 when a page refuses the user")
    void givenRaviIsStaff_whenHeOpensAllTickets_thenHeIsRefused() {
        // given
        browser.signIn("ravi@example.com", PASSWORD);

        // when
        var response = browser.open("/tickets");

        // then
        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body())
                .contains("403 - Access Denied")
                .contains("You do not have permission to access this resource.");
    }

    @Test
    @DisplayName("R3.2 — answers 404 for an address that leads nowhere")
    void givenTheAdministrator_whenTheyOpenAnAddressThatLeadsNowhere_thenItIsNotFound() {
        // given
        browser.signIn("admin@gmail.com", PASSWORD);

        // when
        var response = browser.get("/admin/aliens");

        // then
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("404 - Page Not Found").contains("Go to Homepage");
    }

    @Test
    @DisplayName("R3.2 — answers 404 for a record that does not exist")
    void givenTheAdministrator_whenTheyOpenATicketThatDoesNotExist_thenItIsNotFound() {
        // given
        browser.signIn("admin@gmail.com", PASSWORD);

        // when
        var response = browser.open("/tickets/999999");

        // then
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("404 - Page Not Found");
    }

    @Test
    @DisplayName("R3.3 — shows a server error without details")
    void givenARequestFailed_whenTheContainerShowsItsErrorPage_thenItSaysServerErrorWithoutDetails() {
        // given
        var errorPage = "/errors/500";

        // when
        var response = browser.get(errorPage);

        // then
        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body())
                .contains("500 - Server Error")
                .contains("Go to Homepage")
                .doesNotContain("Exception");
    }

    static String csrfToken(String html) {
        var matcher = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"|value=\"([^\"]+)\"[^>]*name=\"_csrf\"")
                .matcher(html);
        assertThat(matcher.find()).as("a CSRF token in the page").isTrue();
        return matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
    }

    /** A browser with its own cookies that follows redirects only when asked to. */
    static final class Browser {
        private final String base;
        private final HttpClient client;

        Browser(String base) {
            this.base = base;
            this.client = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();
        }

        /** Signs in through the sign-in page, as a person would. */
        void signIn(String email, String password) {
            var page = open("/login");
            var response =
                    post("/login", Map.of("username", email, "password", password, "_csrf", csrfToken(page.body())));
            assertThat(response.headers().firstValue("Location"))
                    .as("signed in as " + email)
                    .hasValueSatisfying(l -> assertThat(l).endsWith("/home"));
        }

        /** Opens the address and follows its redirects, as a browser does. */
        HttpResponse<String> open(String path) {
            var response = get(path);
            for (int hops = 0; hops < 5 && response.statusCode() / 100 == 3; hops++) {
                var location = response.headers().firstValue("Location").orElseThrow();
                response = send(HttpRequest.newBuilder(URI.create(base + "/").resolve(location)));
            }
            return response;
        }

        HttpResponse<String> get(String path) {
            return send(HttpRequest.newBuilder(URI.create(base + path)));
        }

        HttpResponse<String> post(String path, Map<String, String> form) {
            var body = new LinkedHashMap<>(form)
                    .entrySet().stream()
                            .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                            .collect(Collectors.joining("&"));
            return send(HttpRequest.newBuilder(URI.create(base + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)));
        }

        private HttpResponse<String> send(HttpRequest.Builder request) {
            try {
                return client.send(request.header("Accept", "text/html").build(), HttpResponse.BodyHandlers.ofString());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }

        private static String encode(String value) {
            return URLEncoder.encode(value, StandardCharsets.UTF_8);
        }
    }
}
