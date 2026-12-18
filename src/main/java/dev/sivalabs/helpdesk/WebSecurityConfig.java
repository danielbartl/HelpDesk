package dev.sivalabs.helpdesk;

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

@Configuration
@EnableWebSecurity
class WebSecurityConfig {
    private static final String[] PUBLIC_RESOURCES = {
        "/",
        "/css/**",
        "/images/**",
        "/favicon.ico",
        "/actuator/health/**",
        "/actuator/info/**",
        "/error",
        "/errors/**",
        "/login"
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
     * need the ticket, so they are checked with {@link dev.sivalabs.helpdesk.users.control.AccessPolicy}. The Wicket Spring
     * Boot starter fits Wicket in: its form and Ajax calls skip Spring's CSRF check (Wicket's resource isolation
     * guards them), its packaged CSS and scripts are public, and refusals in pages come back here.
     */
    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http.authorizeHttpRequests(r -> r.requestMatchers(PUBLIC_RESOURCES)
                .permitAll()
                .requestMatchers("/admin/**", "/analytics/**")
                .hasRole("ADMIN")
                .anyRequest()
                .authenticated());

        http.formLogin(formLogin ->
                formLogin.loginPage("/login").defaultSuccessUrl("/home").permitAll());

        http.logout(logout -> logout.logoutRequestMatcher(PathPatternRequestMatcher.pathPattern("/logout"))
                .logoutSuccessUrl("/")
                .permitAll());

        return http.build();
    }
}
