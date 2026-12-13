package dev.sivalabs.helpdesk.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
@EnableWebSecurity
class WebSecurityConfig {
    private static final String[] PUBLIC_RESOURCES = {
        "/",
        "/css/**",
        "/js/**",
        "/images/**",
        "/webjars/**",
        "/shadleaf/**",
        "/favicon.ico",
        "/actuator/health/**",
        "/actuator/info/**",
        "/error",
        "/errors/**",
        "/login",
        // Wicket's packaged CSS, scripts and icons, which the landing, sign-in and error pages need too
        "/wicket/resource/**"
    };

    /**
     * The MCP endpoint, for AI clients rather than browsers: HTTP Basic with the user's own email and password, no
     * session and no CSRF token. The tools check what each user may do, as the web pages do.
     */
    @Bean
    @Order(1)
    SecurityFilterChain mcpSecurityFilterChain(HttpSecurity http) {
        http.securityMatcher("/mcp", "/mcp/**")
                .authorizeHttpRequests(r -> r.anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    /**
     * Coarse URL rules: whole areas that only ADMIN may enter. Per-ticket rules ("assigned", "own")
     * need the ticket, so they are checked with {@link dev.sivalabs.helpdesk.users.AccessPolicy}.
     */
    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, @Qualifier("wicketRequests") RequestMatcher wicketRequests) {
        http.authorizeHttpRequests(r -> r.requestMatchers(PUBLIC_RESOURCES)
                .permitAll()
                .requestMatchers("/admin/**", "/analytics/**")
                .hasRole("ADMIN")
                .anyRequest()
                .authenticated());

        // Wicket pages carry no Spring CSRF token: Wicket's own Fetch Metadata check rejects cross-site requests
        http.csrf(csrf -> csrf.ignoringRequestMatchers(wicketRequests));

        http.formLogin(formLogin ->
                formLogin.loginPage("/login").defaultSuccessUrl("/home").permitAll());

        http.logout(logout -> logout.logoutRequestMatcher(PathPatternRequestMatcher.pathPattern("/logout"))
                .logoutSuccessUrl("/")
                .permitAll());

        return http.build();
    }
}
