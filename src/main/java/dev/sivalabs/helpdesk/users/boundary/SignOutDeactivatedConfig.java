package dev.sivalabs.helpdesk.users.boundary;

import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Signs out users who were deactivated since they signed in: a session keeps the account as it was at sign-in, so
 * every request of a signed-in user asks whether it was deactivated. If so, the session ends and the request goes on
 * as a visitor's. Spring Security applies the customizer to every filter chain; the filter itself is no bean, which
 * Spring Boot would register a second time, outside the chains.
 */
@Configuration
class SignOutDeactivatedConfig {
    private static final Logger LOG = LoggerFactory.getLogger(SignOutDeactivatedConfig.class);

    @Bean
    Customizer<HttpSecurity> signOutDeactivatedUsers(UserAccounts userAccounts) {
        // after the session's user is known, before a request without a user becomes a visitor's
        return http -> http.addFilterBefore(new SignOutFilter(userAccounts), AnonymousAuthenticationFilter.class);
    }

    private static class SignOutFilter extends OncePerRequestFilter {
        private final UserAccounts userAccounts;
        private final SecurityContextLogoutHandler signOut = new SecurityContextLogoutHandler();

        SignOutFilter(UserAccounts userAccounts) {
            this.userAccounts = userAccounts;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null
                    && authentication.getPrincipal() instanceof SecurityUser user
                    && userAccounts.isDeactivated(user.getId())) {
                signOut.logout(request, response, authentication);
                LOG.info("User {} signed out: the account was deactivated", user.getId());
            }
            chain.doFilter(request, response);
        }
    }
}
