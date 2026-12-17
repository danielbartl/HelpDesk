package dev.sivalabs.helpdesk;

import org.springframework.boot.web.error.ErrorPage;
import org.springframework.boot.web.error.ErrorPageRegistrar;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

/**
 * The servlet container's error pages are Wicket pages: the Wicket Spring Boot starter registers the filter, which
 * also takes error dispatches ({@code wicket.dispatcher-types}), and {@link HelpDeskWicketApplication} mounts them.
 */
@Configuration
class WicketConfig {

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
}
