package dev.sivalabs.helpdesk;

import dev.jbaby.shadwick.Skin;
import jakarta.servlet.DispatcherType;
import java.util.Arrays;
import org.apache.wicket.RuntimeConfigurationType;
import org.apache.wicket.protocol.http.WicketFilter;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.error.ErrorPage;
import org.springframework.boot.web.error.ErrorPageRegistrar;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Runs Wicket as a servlet filter, after Spring Security. Only the paths of the application's pages reach it; every
 * other request (static files, the MCP endpoint, the actuator) goes on to Spring MVC.
 */
@Configuration
class WicketConfig {

    @Bean
    FilterRegistrationBean<WicketFilter> wicketFilter(
            ApplicationContext applicationContext,
            @Value("${app.theme:#{null}}") @Nullable String theme,
            @Value("${app.skin:vega}") String skin,
            @Value("${app.wicket.configuration:deployment}") String configuration) {
        var application = new HelpDeskWicketApplication(
                applicationContext,
                theme,
                Skin.valueOf(skin.toUpperCase()),
                RuntimeConfigurationType.valueOf(configuration.toUpperCase()));
        var registration = new FilterRegistrationBean<>(new WicketFilter(application));
        // Wicket keeps its applications in a JVM-wide registry by filter name: one name per Spring context, so that
        // tests running several contexts side by side don't collide
        registration.setName("wicket-" + Integer.toHexString(System.identityHashCode(applicationContext)));
        registration.addUrlPatterns(HelpDeskWicketApplication.PATHS);
        // Wicket sees the whole path: the mounts above are absolute
        registration.addInitParameter(WicketFilter.FILTER_MAPPING_PARAM, "/*");
        registration.setOrder(Ordered.LOWEST_PRECEDENCE);
        // the error pages are Wicket pages, which the container reaches with an error dispatch
        registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        return registration;
    }

    /** Refusals, unknown addresses and failures, whoever answers them, show the Wicket error pages. */
    @Bean
    ErrorPageRegistrar errorPages() {
        return registry -> registry.addErrorPages(
                errorPage(HttpStatus.FORBIDDEN),
                errorPage(HttpStatus.NOT_FOUND),
                errorPage(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    private static ErrorPage errorPage(HttpStatus status) {
        return new ErrorPage(status, HelpDeskWicketApplication.ERROR_PAGES + status.value());
    }

    /**
     * The requests Wicket serves, for Spring Security: they carry no Spring CSRF token, since Wicket's own Fetch
     * Metadata check guards them (see {@code WebSecurityConfig}). Not {@code /login}: its form posts to Spring
     * Security, with Spring's token.
     */
    @Bean
    RequestMatcher wicketRequests() {
        return new OrRequestMatcher(Arrays.stream(HelpDeskWicketApplication.PATHS)
                .filter(path -> !path.equals("/login"))
                .map(path -> PathPatternRequestMatcher.pathPattern(path.endsWith("/*") ? path + "*" : path))
                .map(RequestMatcher.class::cast)
                .toList());
    }
}
