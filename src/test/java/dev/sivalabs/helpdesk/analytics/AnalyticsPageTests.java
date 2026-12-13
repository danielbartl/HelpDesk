package dev.sivalabs.helpdesk.analytics;

import static dev.jbaby.wicket.testkit.locator.Locator.locate;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jbaby.wicket.testkit.WicketTestkit;
import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.BrowserLikeWicketTester;
import dev.sivalabs.helpdesk.analytics.boundary.AnalyticsPage;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The analytics page as the administrator uses it, in the whole application: what it shows and how the period is
 * chosen. The rules behind the figures are the requirements in {@link AnalyticsTests}.
 *
 * <p>Every test starts with the seeded categories, the administrator signed in, a resident, Priya, and no staff and no
 * tickets, unless its given says otherwise.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
class AnalyticsPageTests extends BaseIT {
    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    WicketTester tester;
    WicketTestkit page;

    @BeforeEach
    void openABrowser() {
        sql("insert into users(id, email, password, name, role) values (900, 'priya@example.com', 'x', 'Priya Nair',"
                + " 'ROLE_USER')");
        tester = new BrowserLikeWicketTester(applicationContext);
        page = WicketTestkit.of(tester);
    }

    @AfterEach
    void closeTheBrowser() {
        tester.destroy();
    }

    @Test
    void givenRaviWithAnOpenTicketAndOneResolvedInThreeHours_whenTheAdminOpensAnalytics_thenTheFiguresShowIt() {
        // given
        staffMember(901, "Ravi Kumar", true);
        sql("""
                insert into tickets(title, description, priority, status, category_id, created_by, assigned_to,
                                    created_at, resolved_at) values
                ('a', 'd', 'HIGH', 'OPEN', 2, 900, 901, CURRENT_TIMESTAMP, null),
                ('b', 'd', 'LOW', 'RESOLVED', 1, 900, 901, CURRENT_TIMESTAMP - interval '3 hours', CURRENT_TIMESTAMP)
                """);

        // when
        tester.startPage(AnalyticsPage.class);

        // then
        var shown = text(tester.getLastResponseAsString());
        assertThat(shown)
                .contains("All tickets 2")
                .contains("Open or in progress 1")
                .contains("Created / resolved, last 30 days 2 / 1")
                .contains("Average resolution time, last 30 days 3h 0m")
                .contains("Created vs. resolved per day, last 30 days")
                .contains("Tickets by status")
                .contains("Tickets by priority")
                .contains("Tickets by category");
        page.assertRows(locate(ListView.class).withId("priorities"), """
                | priority | priorityResolved | priorityAverage |
                | Low      | 1                | 3h 0m           |
                | Medium   | 0                | —               |
                | High     | 0                | —               |
                | Critical | 0                | —               |
                """);
        page.assertRows(locate(ListView.class).withId("staff"), """
                | name       | open | inProgress | workload | resolved | average |
                | Ravi Kumar | 1    | 0          | 1        | 1        | 3h 0m   |
                """);
    }

    @Test
    void givenNoTicketsAndNoStaff_whenTheAdminOpensAnalytics_thenTheFiguresAreZeroAndNoStaffIsListed() {
        // given no tickets and no staff

        // when
        tester.startPage(AnalyticsPage.class);

        // then
        assertThat(text(tester.getLastResponseAsString()))
                .contains("All tickets 0")
                .contains("Created / resolved, last 30 days 0 / 0")
                .contains("Average resolution time, last 30 days —");
        page.assertVisible(locate(WebMarkupContainer.class).withId("noStaff"));
        tester.assertContains("No staff members yet.");
    }

    @Test
    void givenDeactivatedMohanStillHasAnOpenTicket_whenTheAdminOpensAnalytics_thenHeIsListedAsInactive() {
        // given
        staffMember(904, "Mohan Das", false);
        sql("insert into tickets(title, description, priority, status, category_id, created_by, assigned_to)"
                + " values ('a', 'd', 'LOW', 'OPEN', 1, 900, 904)");

        // when
        tester.startPage(AnalyticsPage.class);

        // then
        page.assertRows(locate(ListView.class).withId("staff"), """
                | name      | inactive | open |
                | Mohan Das | Inactive | 1    |
                """);
    }

    @Test
    void givenTheDashboard_whenTheAdminChoosesTheLast7Days_thenThePeriodStartsSixDaysAgoAndItsChipIsCurrent() {
        // given
        var today = LocalDate.now(ZoneId.systemDefault());

        // when
        tester.startPage(AnalyticsPage.class, new PageParameters().set("days", 7));

        // then
        var shown = tester.getLastResponseAsString();
        assertThat(text(shown))
                .contains(day(today.minusDays(6)) + " – " + day(today))
                .contains("Tickets resolved, last 7 days");
        assertThat(currentChip(shown)).isEqualTo("Last 7 days");
    }

    @Test
    void givenTheDashboard_whenItIsOpenedWithAPeriodNotOffered_thenItShowsTheLast30Days() {
        // given
        var notOffered = new PageParameters().set("days", 1000);

        // when
        tester.startPage(AnalyticsPage.class, notOffered);

        // then
        var shown = tester.getLastResponseAsString();
        assertThat(text(shown)).contains("Tickets resolved, last 30 days");
        assertThat(currentChip(shown)).isEqualTo("Last 30 days");
    }

    // The vocabulary the tests above are written in

    void staffMember(long id, String name, boolean active) {
        sql(
                "insert into users(id, email, password, name, role, active) values (?, ?, 'x', ?, 'ROLE_STAFF', ?)",
                id,
                name.toLowerCase(Locale.ROOT).replace(' ', '.') + "@example.com",
                name,
                active);
    }

    static String day(LocalDate date) {
        return DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault()).format(date);
    }

    /** The text of the period chip marked as the current one; the sidebar marks its Analytics entry too. */
    static String currentChip(String html) {
        return Pattern.compile("<a [^>]*aria-current=\"page\"[^>]*>(.*?)</a>", Pattern.DOTALL)
                .matcher(html)
                .results()
                .map(link -> text(link.group(1)))
                .filter(link -> link.startsWith("Last "))
                .findFirst()
                .orElse("none");
    }

    /** The page's text as a reader sees it: no tags, and every run of white space one space. */
    static String text(String html) {
        return html.replaceAll("(?s)<script.*?</script>", " ")
                .replaceAll("<[^>]+>", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    void sql(String statement, Object... args) {
        tx.executeWithoutResult(s -> jdbcTemplate.update(statement, args));
    }
}
