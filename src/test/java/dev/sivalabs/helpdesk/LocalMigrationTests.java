package dev.sivalabs.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationInitializer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/** A migration that fails under the {@code local} profile stops the startup and leaves the data alone. */
// The test leaves a broken migration history behind, in the database only this profile's context uses. Don't close that
// context with @DirtiesContext: it would stop the RabbitMQ container that the other tests share.
@ActiveProfiles("local")
class LocalMigrationTests extends BaseIT {
    @Autowired
    FlywayMigrationInitializer migrationAtStartup;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate transaction;

    @Test
    void givenDataAndAChangedMigration_whenMigratingAtStartup_thenItFailsAndKeepsTheData() {
        // given
        transaction.executeWithoutResult(_ -> {
            jdbcTemplate.update("insert into categories(name, description) values ('Keep me', 'Entered by hand')");
            jdbcTemplate.update("update flyway_schema_history set checksum = checksum + 1 where version = '001'");
        });

        // when
        var failure = catchThrowable(() -> migrationAtStartup.afterPropertiesSet());

        // then
        assertThat(jdbcTemplate.queryForObject("select count(*) from categories where name = 'Keep me'", Integer.class))
                .isEqualTo(1);
        assertThat(failure).isInstanceOf(FlywayException.class);
    }
}
