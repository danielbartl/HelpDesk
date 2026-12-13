package dev.sivalabs.helpdesk;

import org.apache.wicket.RuntimeConfigurationType;
import org.apache.wicket.protocol.http.WicketFilter;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Runs Wicket as a servlet filter beside Spring MVC, after Spring Security. Only the paths of pages already ported to
 * Wicket reach it; every other request goes on to Spring MVC.
 */
@Configuration
class WicketConfig {

    @Bean
    FilterRegistrationBean<WicketFilter> wicketFilter(
            ApplicationContext applicationContext,
            @Value("${app.theme:#{null}}") @Nullable String theme,
            @Value("${app.wicket.configuration:deployment}") String configuration) {
        var application = new HelpDeskWicketApplication(
                applicationContext, theme, RuntimeConfigurationType.valueOf(configuration.toUpperCase()));
        var registration = new FilterRegistrationBean<>(new WicketFilter(application));
        // Wicket keeps its applications in a JVM-wide registry by filter name: one name per Spring context, so that
        // tests running several contexts side by side don't collide
        registration.setName("wicket-" + Integer.toHexString(System.identityHashCode(applicationContext)));
        registration.addUrlPatterns(HelpDeskWicketApplication.PATHS);
        // Wicket sees the whole path: the mounts above are absolute
        registration.addInitParameter(WicketFilter.FILTER_MAPPING_PARAM, "/*");
        registration.setOrder(Ordered.LOWEST_PRECEDENCE);
        return registration;
    }
}
