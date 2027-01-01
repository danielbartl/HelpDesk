package dev.sivalabs.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sivalabs.helpdesk.users.control.CreateUserCmd;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/** The default configuration logs SQL statements, never the values bound to them. */
@Sql("/test-data.sql")
@ExtendWith(OutputCaptureExtension.class)
class SqlLoggingTests extends BaseIT {
    @Autowired
    UserAccounts userAccounts;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate transaction;

    @Test
    void givenTheDefaultConfiguration_whenAnAccountIsCreated_thenItsEmailAndPasswordHashAreNotLogged(
            CapturedOutput output) {
        // given
        var account = new CreateUserCmd("Kavya Rao", "kavya.private@example.com", "secret-password", Role.ROLE_USER);

        // when
        var id = transaction.execute(_ -> userAccounts.createUser(account));

        // then
        var passwordHash = jdbcTemplate.queryForObject("select password from users where id = ?", String.class, id);
        assertThat(output)
                .contains("insert into users")
                .doesNotContain("kavya.private@example.com")
                .doesNotContain("secret-password")
                .doesNotContain(passwordHash);
    }
}
