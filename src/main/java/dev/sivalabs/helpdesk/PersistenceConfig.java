package dev.sivalabs.helpdesk;

import dev.sivalabs.helpdesk.users.control.AuthUtils;
import java.time.Clock;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingTime")
public class PersistenceConfig {

    /** The time the components read, so tests and sample data can set it. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** When a row was created or changed, from the {@link Clock}. */
    @Bean
    DateTimeProvider auditingTime(Clock clock) {
        return () -> Optional.of(clock.instant());
    }

    @Bean
    public AuditorAware<Long> auditorProvider() {
        return new SpringSecurityAuditorAware();
    }

    static class SpringSecurityAuditorAware implements AuditorAware<Long> {

        @Override
        public @NonNull Optional<Long> getCurrentAuditor() {
            return Optional.ofNullable(AuthUtils.getCurrentUserId());
        }
    }
}
