package dev.sivalabs.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;

/**
 * Who reaches the administrators' pages, and that {@code @PreAuthorize} asks the access policy. What the policy allows
 * is in {@link dev.sivalabs.helpdesk.users.AccessPolicyTests}.
 */
@Import(AuthorizationTests.ProbeConfig.class)
class AuthorizationTests extends BaseIT {

    @Autowired
    Probe probe;

    @AfterEach
    void signOut() {
        TestSecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/residents", "/admin/staff", "/analytics"})
    void givenNobodyIsSignedIn_whenOpeningAnAdministratorsPage_thenTheVisitorIsSentToSignIn(String page) {
        // when
        var response = mvc.get().uri(page);

        // then
        assertThat(response).hasStatus3xxRedirection().redirectedUrl().endsWith("/login");
    }

    @ParameterizedTest(name = "{0} opens {1}")
    @CsvSource({
        "ROLE_STAFF, /admin/residents",
        "ROLE_STAFF, /admin/staff",
        "ROLE_STAFF, /analytics",
        "ROLE_USER, /admin/residents",
        "ROLE_USER, /admin/staff",
        "ROLE_USER, /analytics"
    })
    void givenAStaffMemberOrAResident_whenOpeningAnAdministratorsPage_thenAccessIsRefused(Role role, String page) {
        // given
        signInAs(role);

        // when
        var response = mvc.get().uri(page);

        // then
        assertThat(response).hasStatus(403);
    }

    @Test
    void givenAMethodThatAsksTheAccessPolicy_whenAResidentCallsIt_thenItRuns() {
        // given
        signInAs(Role.ROLE_USER);

        // when
        var result = probe.createTicket();

        // then
        assertThat(result).isEqualTo("ok");
    }

    @Test
    void givenAMethodThatAsksTheAccessPolicy_whenAStaffMemberCallsIt_thenAccessIsRefused() {
        // given
        signInAs(Role.ROLE_STAFF);

        // when
        var refusal = catchThrowable(probe::createTicket);

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
    }

    private static void signInAs(Role role) {
        var user = new SecurityUser(10L, "Somebody", "somebody@example.com", "x", role);
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    static class Probe {
        @PreAuthorize("@accessPolicy.canCreateTicket(principal)")
        public String createTicket() {
            return "ok";
        }
    }

    @TestConfiguration
    static class ProbeConfig {
        @Bean
        Probe probe() {
            return new Probe();
        }
    }
}
