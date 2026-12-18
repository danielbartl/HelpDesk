package dev.sivalabs.helpdesk.analytics.control;

import dev.sivalabs.helpdesk.tickets.control.TicketStatistics;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** view-analytics: the figures of tickets for one of the dashboard's periods, in the caller's transaction. */
@Component
public class Dashboards {
    private final TicketStatistics analytics;

    Dashboards(TicketStatistics analytics) {
        this.analytics = analytics;
    }

    /** The dashboard for the period that ends today, in the server's time zone. */
    public Dashboard dashboard(Period period) {
        var to = LocalDate.now(ZoneId.systemDefault());
        var from = period.from(to);
        return new Dashboard(
                period,
                from,
                to,
                analytics.getBreakdowns(),
                analytics.getCreatedVsResolved(from, to),
                analytics.getResolutionTimes(from, to),
                analytics.getStaffPerformance(from, to));
    }
}
