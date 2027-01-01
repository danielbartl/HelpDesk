package dev.sivalabs.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

/** The configured time zone applies to the application and to its database sessions. */
class TimeZoneTests extends BaseIT {
    @Autowired
    JdbcTemplate jdbcTemplate;

    private TimeZone before;

    /** The application has set its zone by now: it starts before the first test. */
    @BeforeEach
    void rememberTheZone() {
        before = TimeZone.getDefault();
    }

    @AfterEach
    void restoreTheZone() {
        TimeZone.setDefault(before);
    }

    @Test
    void givenTheDefaultConfiguration_whenTheApplicationRuns_thenItAndItsDatabaseSessionsAreInTheCommunitysZone() {
        // when
        var databaseZone = jdbcTemplate.queryForObject("select current_setting('TimeZone')", String.class);

        // then
        assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("Asia/Kolkata"));
        assertThat(databaseZone).isEqualTo("Asia/Kolkata");
    }

    @Test
    void givenAnotherZoneIsConfigured_whenTheApplicationStarts_thenItRunsInThatZone() {
        // given
        var environment = new MockEnvironment().withProperty(TimeZoneEnvironmentPostProcessor.PROPERTY, "UTC");

        // when
        new TimeZoneEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        // then
        assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("UTC"));
    }
}
