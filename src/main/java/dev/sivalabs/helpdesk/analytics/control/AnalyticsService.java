package dev.sivalabs.helpdesk.analytics.control;

import dev.sivalabs.helpdesk.tickets.boundary.TicketAnalyticsAPI;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/** `view-analytics`: the figures of `tickets` for one of the dashboard's periods. */
@Service
public class AnalyticsService {
    private final TicketAnalyticsAPI analytics;

    AnalyticsService(TicketAnalyticsAPI analytics) {
        this.analytics = analytics;
    }

    /** The dashboard for the period that ends today, in the server's time zone. */
    @PreAuthorize("@accessPolicy.canViewAnalytics(principal)")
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
