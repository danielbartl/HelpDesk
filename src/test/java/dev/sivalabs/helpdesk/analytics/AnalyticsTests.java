package dev.sivalabs.helpdesk.analytics;

import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.CRITICAL;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.HIGH;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.LOW;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.MEDIUM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.analytics.boundary.Durations;
import dev.sivalabs.helpdesk.analytics.control.AnalyticsService;
import dev.sivalabs.helpdesk.analytics.control.Period;
import dev.sivalabs.helpdesk.tickets.boundary.CountByGroup;
import dev.sivalabs.helpdesk.tickets.boundary.DailyTicketFlow;
import dev.sivalabs.helpdesk.tickets.boundary.ResolutionTimes;
import dev.sivalabs.helpdesk.tickets.boundary.StaffPerformance;
import dev.sivalabs.helpdesk.tickets.boundary.TicketAnalyticsAPI;
import dev.sivalabs.helpdesk.users.Role;
import dev.sivalabs.helpdesk.users.SecurityUser;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The analytics slice's requirements (see its {@code package-info.java}), one or more tests each.
 *
 * <p>Every test starts with the seeded categories, all active; the administrator, signed in; a resident, Priya; two
 * active staff members, Ravi and Anita; and two deactivated ones, Mohan and Kiran. Nobody handles a category and there
 * are no tickets, unless its given says otherwise. Most tests ask about 1 November 2026, D1.
 */
@Sql("/test-data.sql")
class AnalyticsTests extends BaseIT {
    static final SecurityUser ADMIN = new SecurityUser(1L, "Administrator", "admin@gmail.com", "x", Role.ROLE_ADMIN);
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);
    static final long ANITA = 903L;
    static final long MOHAN = 904L;
    static final LocalDate D1 = LocalDate.of(2026, 11, 1);

    @Autowired
    TicketAnalyticsAPI analytics;

    @Autowired
    AnalyticsService analyticsService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    @BeforeEach
    void givenThePeople() {
        sql("""
                insert into users(id, email, password, name, role, active) values
                (900, 'priya@example.com', 'x', 'Priya Nair', 'ROLE_USER', true),
                (901, 'ravi@example.com', 'x', 'Ravi Kumar', 'ROLE_STAFF', true),
                (903, 'anita@example.com', 'x', 'Anita Sharma', 'ROLE_STAFF', true),
                (904, 'mohan@example.com', 'x', 'Mohan Das', 'ROLE_STAFF', false),
                (905, 'kiran@example.com', 'x', 'Kiran Patel', 'ROLE_STAFF', false)
                """);
        signInAs(ADMIN);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    // R1: Tickets by status, priority and category

    @Test
    @DisplayName("R1.1 — counts every ticket by status and by priority, in order, empty groups as zero")
    void givenThreeTickets_whenTheAdminAsksForTheBreakdowns_thenEveryStatusAndPriorityIsCountedInOrder() {
        // given
        ticket().status("OPEN").priority("HIGH").category(2).add();
        ticket().status("OPEN").priority("LOW").category(2).add();
        ticket().status("CLOSED").priority("HIGH").category(1).add();

        // when
        var breakdowns = analytics.getBreakdowns();

        // then
        assertThat(breakdowns.byStatus())
                .extracting(CountByGroup::key, CountByGroup::label, CountByGroup::count)
                .containsExactly(
                        tuple("OPEN", "Open", 2L),
                        tuple("IN_PROGRESS", "In progress", 0L),
                        tuple("RESOLVED", "Resolved", 0L),
                        tuple("CLOSED", "Closed", 1L));
        assertThat(breakdowns.byPriority())
                .extracting(CountByGroup::label, CountByGroup::count)
                .containsExactly(tuple("Low", 1L), tuple("Medium", 0L), tuple("High", 2L), tuple("Critical", 0L));
    }

    @Test
    @DisplayName("R1.1 — counts every status and priority as zero when there are no tickets")
    void givenNoTickets_whenTheAdminAsksForTheBreakdowns_thenEveryGroupIsZero() {
        // given no tickets

        // when
        var breakdowns = analytics.getBreakdowns();

        // then
        assertThat(breakdowns.byStatus())
                .hasSize(4)
                .extracting(CountByGroup::count)
                .containsOnly(0L);
        assertThat(breakdowns.byPriority())
                .hasSize(4)
                .extracting(CountByGroup::count)
                .containsOnly(0L);
    }

    @Test
    @DisplayName("R1.2 — counts every active category, most tickets first, then by name, empty ones as zero")
    void
            givenTicketsInElectricalAndPlumbing_whenTheAdminAsksForTheBreakdowns_thenCategoriesAreOrderedByCountThenName() {
        // given
        ticket().category(2).add();
        ticket().category(2).add();
        ticket().category(1).add();

        // when
        var byCategory = analytics.getBreakdowns().byCategory();

        // then
        assertThat(byCategory)
                .extracting(CountByGroup::label, CountByGroup::count)
                .containsExactly(
                        tuple("Electrical", 2L),
                        tuple("Plumbing", 1L),
                        tuple("Carpentry", 0L),
                        tuple("Gardening", 0L),
                        tuple("Housekeeping", 0L),
                        tuple("Lift Maintenance", 0L),
                        tuple("Security", 0L));
    }

    @Test
    @DisplayName("R1.3 — counts a deactivated category only when it has tickets, labelled inactive")
    void givenTwoDeactivatedCategoriesOneWithATicket_whenTheAdminAsksForTheBreakdowns_thenOnlyThatOneIsCounted() {
        // given
        ticket().category(7).add();
        sql("update categories set active = false where id in (6, 7)");

        // when
        var byCategory = analytics.getBreakdowns().byCategory();

        // then
        assertThat(byCategory)
                .extracting(CountByGroup::label)
                .contains("Gardening (inactive)")
                .doesNotContain("Gardening", "Lift Maintenance", "Lift Maintenance (inactive)");
    }

    @Test
    @DisplayName("R1.4 — shows the number of tickets and of OPEN or IN_PROGRESS ones")
    void givenATicketInEachStatus_whenTheAdminOpensTheDashboard_thenItShowsFourTicketsTwoOfThemActive() {
        // given
        ticket().status("OPEN").add();
        ticket().status("IN_PROGRESS").add();
        ticket().status("RESOLVED").add();
        ticket().status("CLOSED").add();

        // when
        var dashboard = analyticsService.dashboard(Period.LAST_30_DAYS);

        // then
        assertThat(dashboard.total()).isEqualTo(4);
        assertThat(dashboard.active()).isEqualTo(2);
    }

    // R2: Created vs. resolved

    @Test
    @DisplayName("R2.1 — counts the tickets created and resolved per day, quiet days as zeros")
    void givenTicketsAroundThreeDays_whenTheAdminAsksForTheFlow_thenEachDayHasItsCounts() {
        // given
        ticket().createdAt(at(D1, 9)).resolvedAt(at(D1.plusDays(2), 10)).add();
        ticket().createdAt(at(D1, LocalTime.of(23, 59))).add();
        ticket().createdAt(at(D1.plusDays(2), 0))
                .resolvedAt(at(D1.plusDays(2), 18))
                .add();
        ticket().createdAt(at(D1.minusDays(1), 12))
                .resolvedAt(at(D1.plusDays(3), 0))
                .add(); // both outside

        // when
        var flow = analytics.getCreatedVsResolved(D1, D1.plusDays(2));

        // then
        assertThat(flow)
                .containsExactly(
                        new DailyTicketFlow(D1, 2, 0),
                        new DailyTicketFlow(D1.plusDays(1), 0, 0),
                        new DailyTicketFlow(D1.plusDays(2), 1, 2));
    }

    @Test
    @DisplayName("R2.1 — reports a single quiet day as zeros")
    void givenNoTickets_whenTheAdminAsksForTheFlowOfOneDay_thenThatDayIsZero() {
        // given no tickets

        // when
        var flow = analytics.getCreatedVsResolved(D1, D1);

        // then
        assertThat(flow).containsExactly(new DailyTicketFlow(D1, 0, 0));
    }

    @Test
    @DisplayName("R2.2 — does not count a ticket that was resolved and reopened")
    void givenATicketResolvedOnD1AndReopened_whenTheAdminAsksForTheFlow_thenNothingWasResolved() {
        // given: reopening clears when the ticket was resolved (tickets R5.3)
        ticket().status("IN_PROGRESS").createdAt(at(D1, 8)).add();

        // when
        var flow = analytics.getCreatedVsResolved(D1, D1);

        // then
        assertThat(flow).containsExactly(new DailyTicketFlow(D1, 1, 0));
    }

    @Test
    @DisplayName("R2.2 — counts a closed ticket on the day it was resolved, not the day it was closed")
    void givenATicketResolvedOnD1AndClosedTheNextDay_whenTheAdminAsksForTheFlow_thenItCountsOnD1() {
        // given
        ticket().status("CLOSED")
                .createdAt(at(D1.minusDays(5), 9))
                .resolvedAt(at(D1, 10))
                .closedAt(at(D1.plusDays(1), 10))
                .add();

        // when
        var flow = analytics.getCreatedVsResolved(D1, D1.plusDays(1));

        // then
        assertThat(flow).extracting(DailyTicketFlow::resolved).containsExactly(1L, 0L);
    }

    @Test
    @DisplayName("R2.3 — shows the number of tickets created and resolved in the period")
    void givenTicketsInsideAndOutsideTheLast30Days_whenTheAdminOpensTheDashboard_thenOnlyThoseInsideAreCounted() {
        // given
        var now = OffsetDateTime.now();
        ticket().createdAt(now.minusHours(5)).resolvedAt(now.minusHours(1)).add();
        ticket().createdAt(now.minusHours(2)).add();
        ticket().createdAt(now.minusDays(40)).resolvedAt(now.minusDays(39)).add();

        // when
        var dashboard = analyticsService.dashboard(Period.LAST_30_DAYS);

        // then
        assertThat(dashboard.created()).isEqualTo(2);
        assertThat(dashboard.resolved()).isEqualTo(1);
    }

    // R3: Resolution time

    @Test
    @DisplayName("R3.1 — averages the resolution time of the tickets resolved in the period, overall and per priority")
    void givenTicketsResolvedInAndAroundThePeriod_whenTheAdminAsksForResolutionTimes_thenThoseInsideAreAveraged() {
        // given
        ticket().priority("HIGH").createdAt(at(D1, 8)).resolvedAt(at(D1, 10)).add(); // 2h
        ticket().priority("HIGH")
                .status("CLOSED")
                .createdAt(at(D1, 8))
                .resolvedAt(at(D1, 14))
                .add(); // 6h
        ticket().priority("LOW")
                .createdAt(at(D1.minusDays(1), 9))
                .resolvedAt(at(D1.plusDays(1), 9))
                .add(); // 48h
        ticket().priority("LOW").createdAt(at(D1, 8)).add(); // not resolved
        ticket().priority("CRITICAL")
                .createdAt(at(D1, 8))
                .resolvedAt(at(D1.plusDays(5), 8))
                .add(); // resolved after the period

        // when
        var times = analytics.getResolutionTimes(D1, D1.plusDays(1));

        // then
        assertThat(times.resolvedCount()).isEqualTo(3);
        assertThat(times.average()).isEqualTo(Duration.ofHours(56).dividedBy(3));
        assertThat(times.byPriority())
                .extracting(
                        ResolutionTimes.ByPriority::priority,
                        ResolutionTimes.ByPriority::resolvedCount,
                        ResolutionTimes.ByPriority::average)
                .containsExactly(
                        tuple(LOW, 1L, Duration.ofHours(48)),
                        tuple(MEDIUM, 0L, null),
                        tuple(HIGH, 2L, Duration.ofHours(4)),
                        tuple(CRITICAL, 0L, null));
    }

    @Test
    @DisplayName("R3.2 — shows no average when no ticket was resolved in the period")
    void givenOnlyAnOpenTicket_whenTheAdminAsksForResolutionTimes_thenThereIsNoAverage() {
        // given
        ticket().createdAt(at(D1, 8)).add();

        // when
        var times = analytics.getResolutionTimes(D1, D1);

        // then
        assertThat(times.resolvedCount()).isZero();
        assertThat(times.average()).isNull();
        assertThat(times.byPriority())
                .extracting(ResolutionTimes.ByPriority::average)
                .containsOnlyNulls();
    }

    // R4: Staff workload and performance

    @Test
    @DisplayName("R4.1 — shows each staff member's open work and what they resolved in the period, with its average")
    void givenWorkForRaviAndAnita_whenTheAdminAsksForStaffPerformance_thenEachHasTheirCountsAndAverage() {
        // given
        ticket().status("OPEN").assignedTo(RAVI.getId()).add();
        ticket().status("IN_PROGRESS").assignedTo(RAVI.getId()).add();
        ticket().status("RESOLVED")
                .assignedTo(RAVI.getId())
                .createdAt(at(D1, 8))
                .resolvedAt(at(D1, 12))
                .add(); // 4h
        ticket().status("OPEN").assignedTo(ANITA).add();
        ticket().status("CLOSED")
                .assignedTo(ANITA)
                .createdAt(at(D1, 8))
                .resolvedAt(at(D1, 10))
                .add(); // 2h
        ticket().status("CLOSED")
                .assignedTo(ANITA)
                .createdAt(at(D1, 8))
                .resolvedAt(at(D1, 16))
                .add(); // 8h
        ticket().status("CLOSED")
                .assignedTo(ANITA)
                .createdAt(at(D1.minusDays(9), 8))
                .resolvedAt(at(D1.minusDays(9), 9))
                .add(); // before the period
        ticket().status("OPEN").add(); // unassigned

        // when
        var staff = analytics.getStaffPerformance(D1, D1);

        // then
        assertThat(staff)
                .containsExactly(
                        new StaffPerformance(901L, "Ravi Kumar", true, 1, 1, 1, Duration.ofHours(4)),
                        new StaffPerformance(903L, "Anita Sharma", true, 1, 0, 2, Duration.ofHours(5)));
    }

    @Test
    @DisplayName("R4.1 — shows an idle staff member with no work and no average")
    void givenNoTickets_whenTheAdminAsksForStaffPerformance_thenEveryoneIsIdleWithoutAnAverage() {
        // given no tickets

        // when
        var staff = analytics.getStaffPerformance(D1, D1);

        // then
        assertThat(staff).isNotEmpty().allSatisfy(member -> {
            assertThat(member.workload()).isZero();
            assertThat(member.resolvedInPeriod()).isZero();
            assertThat(member.averageResolutionTime()).isNull();
        });
    }

    @Test
    @DisplayName("R4.2 — lists every active staff member, and an inactive one only with work in the period")
    void givenDeactivatedMohanResolvedATicketAndKiranDidNothing_whenTheAdminAsksForStaff_thenMohanIsListedNotKiran() {
        // given
        ticket().status("RESOLVED")
                .assignedTo(MOHAN)
                .createdAt(at(D1, 8))
                .resolvedAt(at(D1, 9))
                .add();

        // when
        var staff = analytics.getStaffPerformance(D1, D1);

        // then
        assertThat(staff)
                .extracting(StaffPerformance::name, StaffPerformance::active)
                .containsExactlyInAnyOrder(
                        tuple("Ravi Kumar", true), tuple("Anita Sharma", true), tuple("Mohan Das", false));
    }

    @Test
    @DisplayName("R4.2 — lists an inactive staff member who still has open tickets")
    void givenDeactivatedMohanStillHasAnOpenTicket_whenTheAdminAsksForStaff_thenMohanIsListed() {
        // given
        ticket().status("OPEN").assignedTo(MOHAN).add();

        // when
        var staff = analytics.getStaffPerformance(D1, D1);

        // then
        assertThat(staff)
                .extracting(StaffPerformance::name)
                .contains("Mohan Das")
                .doesNotContain("Kiran Patel");
    }

    @Test
    @DisplayName("R4.3 — lists the busiest staff member first")
    void givenRaviHasTwoOpenTicketsAndAnitaOne_whenTheAdminAsksForStaff_thenRaviComesFirst() {
        // given
        ticket().status("OPEN").assignedTo(ANITA).add();
        ticket().status("OPEN").assignedTo(RAVI.getId()).add();
        ticket().status("IN_PROGRESS").assignedTo(RAVI.getId()).add();

        // when
        var staff = analytics.getStaffPerformance(D1, D1);

        // then
        assertThat(staff).extracting(StaffPerformance::name).containsExactly("Ravi Kumar", "Anita Sharma");
    }

    @Test
    @DisplayName("R4.3 — lists equally busy staff members by name")
    void givenRaviAndAnitaEquallyIdle_whenTheAdminAsksForStaff_thenTheyAreListedByName() {
        // given no tickets

        // when
        var staff = analytics.getStaffPerformance(D1, D1);

        // then
        assertThat(staff).extracting(StaffPerformance::name).containsExactly("Anita Sharma", "Ravi Kumar");
    }

    // R5: Periods

    @ParameterizedTest
    @ValueSource(ints = {7, 30, 90})
    @DisplayName("R5.1 — reports on the last 7, 30 or 90 days up to today")
    void givenAnOfferedPeriod_whenTheAdminOpensTheDashboard_thenItEndsTodayAndHasThatManyDays(int days) {
        // given
        var period = Period.ofDays(String.valueOf(days));
        var today = LocalDate.now(ZoneId.systemDefault());

        // when
        var dashboard = analyticsService.dashboard(period);

        // then
        assertThat(dashboard.to()).isEqualTo(today);
        assertThat(dashboard.from()).isEqualTo(today.minusDays(days - 1L));
        assertThat(dashboard.flow()).hasSize(days);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "1", "1000", "abc"})
    @DisplayName("R5.1 — reports on the last 30 days when no period, or one not offered, is asked for")
    void givenNoOrAnUnofferedPeriod_whenTheDashboardIsAskedFor_thenItCoversTheLast30Days(@Nullable String days) {
        // given
        var period = Period.ofDays(days);

        // when
        var dashboard = analyticsService.dashboard(period);

        // then
        assertThat(dashboard.flow()).hasSize(30);
    }

    @Test
    @DisplayName("R5.2 — rejects a period that ends before it starts")
    void givenAPeriodEndingBeforeItStarts_whenTheAdminAsksForAnyFigures_thenItIsRejected() {
        // given
        var to = D1.minusDays(1);

        // when
        List<Runnable> asks = List.of(
                () -> analytics.getCreatedVsResolved(D1, to),
                () -> analytics.getResolutionTimes(D1, to),
                () -> analytics.getStaffPerformance(D1, to));

        // then
        assertThat(asks).allSatisfy(ask -> assertThatThrownBy(ask::run).isInstanceOf(IllegalArgumentException.class));
    }

    @Test
    @DisplayName("R5.2 — rejects created vs. resolved for more than 366 days")
    void givenAPeriodOf367Days_whenTheAdminAsksForTheFlow_thenItIsRejectedButNot366() {
        // given
        var longest = D1.plusDays(TicketAnalyticsAPI.MAX_DAYS - 1);

        // when
        var flow = analytics.getCreatedVsResolved(D1, longest);
        var tooLong = (Runnable) () -> analytics.getCreatedVsResolved(D1, longest.plusDays(1));

        // then
        assertThat(flow).hasSize(366);
        assertThatThrownBy(tooLong::run).isInstanceOf(IllegalArgumentException.class);
    }

    // R6: The dashboard

    @Test
    @DisplayName("R6.1 — shows durations as days and hours, hours and minutes, or minutes, and none as a dash")
    void givenDurationsOfEverySize_whenTheyAreShown_thenEachHasItsShortForm() {
        // given
        var durations = new Duration[] {
            Duration.ofHours(52), Duration.ofMinutes(195), Duration.ofMinutes(45), Duration.ofSeconds(20), null
        };

        // when
        var shown = Arrays.stream(durations).map(Durations::humanize).toList();

        // then
        assertThat(shown).containsExactly("2d 4h", "3h 15m", "45m", "1m", "—");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ravi", "Priya"})
    @DisplayName("R6.2 — refuses analytics to anyone but an admin")
    void givenAStaffMemberOrAResident_whenTheyAskForAnalytics_thenTheyAreRefused(String who) {
        // given
        signInAs(who.equals("Ravi") ? RAVI : PRIYA);

        // when
        List<Runnable> asks = List.of(
                () -> analyticsService.dashboard(Period.DEFAULT),
                () -> analytics.getBreakdowns(),
                () -> analytics.getCreatedVsResolved(D1, D1),
                () -> analytics.getResolutionTimes(D1, D1),
                () -> analytics.getStaffPerformance(D1, D1));

        // then
        assertThat(asks).allSatisfy(ask -> assertThatThrownBy(ask::run).isInstanceOf(AccessDeniedException.class));
    }

    @Test
    @DisplayName("R6.3 — refuses the analytics page to anyone but an admin")
    void givenAStaffMemberOrAResident_whenTheyOpenTheAnalyticsPage_thenAccessIsRefused() {
        // given
        var others = List.of(RAVI, PRIYA);

        // when
        var responses = others.stream()
                .map(other -> mvc.get().uri("/admin/analytics").with(user(other)))
                .toList();

        // then
        assertThat(responses).allSatisfy(response -> assertThat(response).hasStatus(403));
    }

    // The vocabulary the tests above are written in

    /** A local time of day in the server's time zone, as an absolute instant for a {@code timestamptz} column. */
    static OffsetDateTime at(LocalDate day, int hour) {
        return at(day, LocalTime.of(hour, 0));
    }

    static OffsetDateTime at(LocalDate day, LocalTime time) {
        return day.atTime(time).atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    /**
     * A ticket Priya raised: MEDIUM, in Plumbing, created now, unassigned and OPEN, unless told otherwise; one given a
     * resolution time and no status is RESOLVED.
     */
    TicketRow ticket() {
        return new TicketRow();
    }

    final class TicketRow {
        private String status = "OPEN";
        private String priority = "MEDIUM";
        private long category = 1;
        private @Nullable Long assignedTo;
        private @Nullable OffsetDateTime createdAt;
        private @Nullable OffsetDateTime resolvedAt;
        private @Nullable OffsetDateTime closedAt;

        TicketRow status(String value) {
            status = value;
            return this;
        }

        TicketRow priority(String value) {
            priority = value;
            return this;
        }

        TicketRow category(long value) {
            category = value;
            return this;
        }

        TicketRow assignedTo(long value) {
            assignedTo = value;
            return this;
        }

        TicketRow createdAt(OffsetDateTime value) {
            createdAt = value;
            return this;
        }

        TicketRow resolvedAt(OffsetDateTime value) {
            resolvedAt = value;
            if (status.equals("OPEN")) {
                status = "RESOLVED";
            }
            return this;
        }

        TicketRow closedAt(OffsetDateTime value) {
            closedAt = value;
            return this;
        }

        /** Stores the ticket and returns its id. */
        long add() {
            var id = tx.execute(s -> jdbcTemplate.queryForObject(
                    "insert into tickets(title, description, priority, status, category_id, created_by, assigned_to,"
                            + " created_at, resolved_at, closed_at) values ('t', 'd', ?, ?, ?, 900, ?,"
                            + " coalesce(?, CURRENT_TIMESTAMP), ?, ?) returning id",
                    Long.class,
                    priority,
                    status,
                    category,
                    assignedTo,
                    createdAt,
                    resolvedAt,
                    closedAt));
            return Objects.requireNonNull(id);
        }
    }

    static void signInAs(SecurityUser user) {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    void sql(String statement, Object... args) {
        tx.executeWithoutResult(s -> jdbcTemplate.update(statement, args));
    }
}
