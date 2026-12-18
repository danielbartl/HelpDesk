/// # Analytics
/// > Show administrators how the help desk is doing: how many tickets there are and where, how fast they are
/// > resolved, and how much work each staff member has.
///
/// The figures are computed by `tickets`, which owns the tickets, through `TicketStatistics`. Their requirements are
/// stated here, with the dashboard that shows them.
///
/// ## Operations
/// - `view-analytics`: the dashboard for the last 7, 30 or 90 days (`Analytics.dashboard`, `AnalyticsPage`)
/// - `report-ticket-analytics`: the figures behind it, in `tickets` (`TicketStatistics.getBreakdowns`,
///   `getCreatedVsResolved`, `getResolutionTimes`, `getStaffPerformance`)
///
/// ## Requirements
/// ### R1: Tickets by status, priority and category
/// - R1.1 — The component shall count every ticket by status in workflow order and by priority in severity order, a
///   status or priority without tickets counted as zero.
/// - R1.2 — The component shall count every ticket by active category, a category without tickets counted as zero,
///   ordered by count, most first, then by name.
/// - R1.3 — The component shall count a deactivated category only when it has tickets, labelled "(inactive)".
/// - R1.4 — The component shall show the number of tickets and the number of OPEN or IN_PROGRESS tickets.
///
/// ### R2: Created vs. resolved
/// - R2.1 — The component shall count the tickets created and the tickets resolved on each day of the period, in the
///   server's time zone, a day without either counted as zeros.
/// - R2.2 — The component shall count a ticket as resolved on the day it was last resolved; a ticket reopened and not
///   resolved again shall not count, and closing it shall not change the day.
/// - R2.3 — The component shall show the number of tickets created and resolved in the period.
///
/// ### R3: Resolution time
/// - R3.1 — The component shall average the time from creation to resolution of the tickets resolved in the period,
///   overall and per priority in severity order.
/// - R3.2 — When no ticket was resolved in the period, overall or for a priority, the component shall show no average.
///
/// ### R4: Staff workload and performance
/// - R4.1 — The component shall show each staff member's OPEN and IN_PROGRESS tickets now, and the tickets assigned to
/// them
///   that were resolved in the period with their average resolution time. Unassigned tickets count for nobody.
/// - R4.2 — The component shall list every active staff member, and an inactive one only when they have OPEN or
///   IN_PROGRESS tickets or resolved some in the period, labelled inactive.
/// - R4.3 — The component shall list the staff busiest first, by OPEN and IN_PROGRESS tickets, then by name.
///
/// ### R5: Periods
/// - R5.1 — The component shall report on the last 7, 30 or 90 days up to today, and on the last 30 days when no period
///   or another one is asked for.
/// - R5.2 — If a period ends before it starts, or one of created vs. resolved is longer than 366 days, then the
/// component
///   shall reject it.
///
/// ### R6: The dashboard
/// - R6.1 — The component shall show durations as days and hours ("2d 4h"), hours and minutes ("3h 15m") or minutes
///   ("45m"), a duration under a minute as "1m", and no duration as "—".
/// - R6.2 — If anyone but an ADMIN asks for analytics, then the component shall refuse.
/// - R6.3 — If anyone but an ADMIN opens the analytics page, then the component shall refuse access.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Calls
/// - `TicketStatistics` from `tickets`: the figures (R1–R5)
/// - `AccessPolicy` from `users`: who may view analytics (R6.2, R6.3)
///
/// ## Entities
/// - none: the component keeps nothing; it reads the tickets through `TicketStatistics`
///
/// ## Out of scope
/// - the tickets, the categories and the staff themselves (`tickets`, `categories`, `staff`)
/// - exporting the figures, and periods other than the last 7, 30 or 90 days
@ApplicationModule(displayName = "Analytics")
package dev.sivalabs.helpdesk.analytics;

import org.springframework.modulith.ApplicationModule;
