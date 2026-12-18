package dev.sivalabs.helpdesk.analytics.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the analytics page lives. */
@Component
class AnalyticsMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/admin/analytics", AnalyticsPage.class);
    }
}
