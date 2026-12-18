package dev.sivalabs.helpdesk.analytics.boundary;

import dev.sivalabs.helpdesk.analytics.control.Dashboard;
import dev.sivalabs.helpdesk.analytics.control.Dashboards;
import dev.sivalabs.helpdesk.analytics.control.Period;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The analytics page's entry point: the dashboard in one read-only transaction, for ADMIN only. */
@Component
public class Analytics {
    private final Dashboards dashboards;

    Analytics(Dashboards dashboards) {
        this.dashboards = dashboards;
    }

    /** The dashboard for the period that ends today, in the server's time zone. */
    @Transactional(readOnly = true)
    @PreAuthorize("@accessPolicy.canViewAnalytics(principal)")
    public Dashboard dashboard(Period period) {
        return dashboards.dashboard(period);
    }
}
