package dev.sivalabs.helpdesk.notifications;

import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.CRITICAL;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.HIGH;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.LOW;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.IN_PROGRESS;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.OPEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.notifications.control.Emails;
import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.tickets.control.TicketMessagingConfig;
import dev.sivalabs.helpdesk.tickets.entity.TicketAssignedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCommentAddedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCreatedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketSnapshot;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatusChangedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketUpdatedEvent;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ticket events, as they arrive from the tickets exchange, email the people concerned with a copy to the
 * administrator.
 *
 * <p>Every test starts with Priya's power outage, ticket #1, assigned to Ravi; Ravi and Anita both handle Electrical.
 */
@Sql("/test-data.sql")
class TicketNotificationTests extends BaseIT {
    static final String CC = "admin@gmail.com";

    @MockitoBean
    Emails emails;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    void sql(String statement, Object... args) {
        tx.executeWithoutResult(s -> jdbcTemplate.update(statement, args));
    }

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    RabbitTemplate rabbitTemplate;

    /**
     * Deactivates the staff member as the staff component does it, in one transaction: the account becomes inactive and
     * {@link StaffDeactivatedEvent} is published. The staff component's own tests cover when it publishes the event.
     */
    void deactivate(long staffId) {
        tx.executeWithoutResult(s -> {
            jdbcTemplate.update("update users set active = false where id = ?", staffId);
            events.publishEvent(new StaffDeactivatedEvent(staffId));
        });
    }

    @BeforeEach
    void setUp() {
        sql("""
                insert into users(id, email, password, name, role) values
                (900, 'priya@example.com', 'x', 'Priya Nair', 'ROLE_USER'),
                (901, 'ravi@example.com', 'x', 'Ravi Kumar', 'ROLE_STAFF'),
                (903, 'anita@example.com', 'x', 'Anita Sharma', 'ROLE_STAFF')
                """);
        sql("insert into staff_categories(user_id, category_id) values (901, 2), (903, 2)");
        sql("""
                insert into tickets(id, title, description, priority, status, category_id, created_by, assigned_to)
                values (1, 'Power outage', 'No power', 'HIGH', 'OPEN', 2, 900, 901)
                """);
        clearInvocations(emails);
    }

    record Sent(List<String> to, List<String> cc, String subject, String body) {}

    @SuppressWarnings("unchecked")
    Sent awaitEmail(String subjectStart) {
        var to = ArgumentCaptor.forClass(List.class);
        var cc = ArgumentCaptor.forClass(List.class);
        var subject = ArgumentCaptor.forClass(String.class);
        var body = ArgumentCaptor.forClass(String.class);
        return await().atMost(Duration.ofSeconds(10))
                .until(
                        () -> {
                            try {
                                verify(emails, atLeastOnce())
                                        .sendHtml(
                                                anyString(),
                                                to.capture(),
                                                cc.capture(),
                                                subject.capture(),
                                                body.capture());
                            } catch (AssertionError e) {
                                return null;
                            }
                            for (int i = subject.getAllValues().size() - 1; i >= 0; i--) {
                                if (subject.getAllValues().get(i).startsWith(subjectStart)) {
                                    return new Sent(
                                            to.getAllValues().get(i),
                                            cc.getAllValues().get(i),
                                            subject.getAllValues().get(i),
                                            body.getAllValues().get(i));
                                }
                            }
                            return null;
                        },
                        sent -> sent != null);
    }

    @Test
    void givenRaviAndAnitaHandleElectrical_whenPriyasNewTicketIsGivenToAnita_thenAnitaIsEmailedWithTheAdminCopied() {
        // given
        var ticket = new TicketSnapshot(2L, "Lights flickering", OPEN, LOW, 900L, 903L);

        // when
        send(new TicketCreatedEvent(ticket, 900L));

        // then
        var sent = awaitEmail("Ticket #2");
        assertThat(sent.subject()).endsWith("created: Lights flickering");
        // Priya raised it herself, so only the assignee is told.
        assertThat(sent.to()).containsExactly("anita@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body())
                .contains("<strong>Priya Nair</strong> raised a new ticket.")
                .contains("Anita Sharma")
                .contains("<html");
    }

    @Test
    void givenPriyasTicketAssignedToRavi_whenRaviStartsWork_thenPriyaIsEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, 900L, 901L);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, 901L));

        // then
        var sent = awaitEmail("Ticket #1 is now In progress");
        assertThat(sent.to()).containsExactly("priya@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body()).contains("moved from <strong>Open</strong>").contains("Changed by Ravi Kumar.");
    }

    @Test
    void givenPriyasTicketAssignedToRavi_whenTheAdminGivesItToAnita_thenPriyaAnitaAndRaviAreEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, 900L, 903L);

        // when
        send(new TicketAssignedEvent(ticket, 901L, 1L));

        // then
        var sent = awaitEmail("Ticket #1 assigned");
        assertThat(sent.to()).containsExactly("priya@example.com", "anita@example.com", "ravi@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body())
                .contains("<strong>Anita Sharma</strong> (previously <span>Ravi Kumar</span>).")
                .contains("Changed by Administrator.");
    }

    @Test
    void givenPriyasTicketAssignedToRavi_whenTheAdminUpdatesIt_thenPriyaAndRaviAreEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage in B block", OPEN, CRITICAL, 900L, 901L);

        // when
        send(new TicketUpdatedEvent(ticket, 1L));

        // then
        var sent = awaitEmail("Ticket #1 updated");
        assertThat(sent.to()).containsExactly("priya@example.com", "ravi@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body())
                .contains("<strong>Administrator</strong> updated the ticket")
                .contains("Critical");
    }

    @Test
    void givenPriyasTicketAssignedToRavi_whenPriyaComments_thenRaviIsEmailedWithALinkToTheTicket() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, 900L, 901L);

        // when
        send(new TicketCommentAddedEvent(ticket, "Any update?", 900L));

        // then
        var sent = awaitEmail("New comment on ticket #1");
        assertThat(sent.to()).containsExactly("ravi@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body())
                .contains("<strong>Priya Nair</strong> commented:")
                .contains("Any update?")
                .contains("href=\"http://localhost:8080/tickets/1\"");
    }

    @Test
    void givenPriyasTicketAssignedToRavi_whenRaviIsDeactivated_thenPriyaAndAnitaAreEmailedAboutTheHandOver() {
        // given Priya's ticket assigned to Ravi, and Anita also handling Electrical

        // when
        deactivate(901);

        // then
        var sent = awaitEmail("Ticket #1 assigned");
        // Ravi is deactivated, so the handover isn't sent there.
        assertThat(sent.to()).containsExactly("priya@example.com", "anita@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body()).contains("previous assignee was deactivated");
    }

    @Test
    void givenPriyaIsDeactivated_whenTheAdminUpdatesPriyasTicket_thenOnlyRaviIsEmailedAndPriyaIsStillNamed() {
        // given
        sql("update users set active = false where id = 900");
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, CRITICAL, 900L, 901L);

        // when
        send(new TicketUpdatedEvent(ticket, 1L));

        // then
        var sent = awaitEmail("Ticket #1 updated");
        assertThat(sent.to()).containsExactly("ravi@example.com");
        assertThat(sent.cc()).containsExactly(CC);
        assertThat(sent.body()).contains("Priya Nair");
    }

    @Test
    void givenPriyaIsDeactivated_whenRaviMovesPriyasTicket_thenTheAdminAloneIsEmailed() {
        // given
        sql("update users set active = false where id = 900");
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, 900L, 901L);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, 901L));

        // then
        var sent = awaitEmail("Ticket #1 is now In progress");
        assertThat(sent.to()).containsExactly(CC);
        assertThat(sent.cc()).isEmpty();
    }

    /** Sends the event as the tickets component does once its change is committed. */
    void send(TicketEvent event) {
        rabbitTemplate.convertAndSend(TicketMessagingConfig.EXCHANGE, TicketMessagingConfig.routingKey(event), event);
    }
}
