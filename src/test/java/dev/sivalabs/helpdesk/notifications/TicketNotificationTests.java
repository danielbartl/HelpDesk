package dev.sivalabs.helpdesk.notifications;

import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.CRITICAL;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.HIGH;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.LOW;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.IN_PROGRESS;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.OPEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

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
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The notifications component's requirements (see its {@code package-info.java}), one or more tests each. The ticket
 * events arrive as `tickets` sends them, through the tickets exchange.
 *
 * <p>Every test starts with Priya's power outage, ticket #1, assigned to Ravi; Ravi and Anita both handle Electrical;
 * and a mail server that takes every email.
 */
@Sql("/test-data.sql")
@ExtendWith(OutputCaptureExtension.class)
class TicketNotificationTests extends BaseIT {
    static final long ADMIN = 1L;
    static final long PRIYA = 900L;
    static final long RAVI = 901L;
    static final long ANITA = 903L;

    static final String ADMIN_ADDRESS = "admin@gmail.com";
    static final String SET_ASIDE = "helpdesk.notifications.ticket-events.dlq";

    record Email(List<String> to, List<String> cc, String subject, String body) {}

    /** Stands in for the mail server: {@link #givenPriyasTicket} keeps what it takes in {@link #taken}. */
    @MockitoBean
    Emails emails;

    final List<Email> taken = new CopyOnWriteArrayList<>();
    final List<Instant> tries = new CopyOnWriteArrayList<>();
    final AtomicInteger refusals = new AtomicInteger();

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    RabbitTemplate rabbitTemplate;

    @Autowired
    AmqpAdmin amqpAdmin;

    @BeforeEach
    void givenPriyasTicket() {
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
        doAnswer(call -> {
                    tries.add(Instant.now());
                    if (refusals.getAndDecrement() > 0) {
                        throw new MailSendException("The mail server is unavailable");
                    }
                    return taken.add(new Email(
                            call.getArgument(1), call.getArgument(2), call.getArgument(3), call.getArgument(4)));
                })
                .when(emails)
                .sendHtml(any(), any(), any(), any(), any());
    }

    // R1: Who is told

    @Test
    @DisplayName("R1.1 — emails the person who raised the ticket and its assignee")
    void givenPriyasTicketAssignedToRavi_whenTheAdminUpdatesIt_thenPriyaAndRaviAreEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, CRITICAL, PRIYA, RAVI);

        // when
        send(new TicketUpdatedEvent(ticket, ADMIN));

        // then
        var email = awaitEmail("Ticket #1 updated");
        assertThat(email.to()).containsExactly("priya@example.com", "ravi@example.com");
    }

    @Test
    @DisplayName("R1.2 — emails the previous assignee too")
    void givenPriyasTicketAssignedToRavi_whenTheAdminGivesItToAnita_thenPriyaAnitaAndRaviAreEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, PRIYA, ANITA);

        // when
        send(new TicketAssignedEvent(ticket, RAVI, ADMIN));

        // then
        var email = awaitEmail("Ticket #1 assigned");
        assertThat(email.to()).containsExactly("priya@example.com", "anita@example.com", "ravi@example.com");
    }

    @Test
    @DisplayName("R1.3 — does not email the assignee about their own change")
    void givenPriyasTicketAssignedToRavi_whenRaviStartsWork_thenOnlyPriyaIsEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, PRIYA, RAVI);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, RAVI));

        // then
        var email = awaitEmail("Ticket #1 is now In progress");
        assertThat(email.to()).containsExactly("priya@example.com");
    }

    @Test
    @DisplayName("R1.3 — does not email the raiser about their own change")
    void givenPriyasTicketAssignedToRavi_whenPriyaComments_thenOnlyRaviIsEmailed() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, PRIYA, RAVI);

        // when
        send(new TicketCommentAddedEvent(ticket, "Any update?", PRIYA));

        // then
        var email = awaitEmail("New comment on ticket #1");
        assertThat(email.to()).containsExactly("ravi@example.com");
    }

    @Test
    @DisplayName("R1.4 — does not email a deactivated resident, but still names them")
    void givenPriyaIsDeactivated_whenTheAdminUpdatesPriyasTicket_thenOnlyRaviIsEmailedAndPriyaIsStillNamed() {
        // given
        sql("update users set active = false where id = ?", PRIYA);
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, CRITICAL, PRIYA, RAVI);

        // when
        send(new TicketUpdatedEvent(ticket, ADMIN));

        // then
        var email = awaitEmail("Ticket #1 updated");
        assertThat(email.to()).containsExactly("ravi@example.com");
        assertThat(email.body()).contains("Priya Nair");
    }

    @Test
    @DisplayName("R1.4 — does not email the deactivated staff member whose ticket is handed over")
    void givenPriyasTicketAssignedToRavi_whenRaviIsDeactivated_thenPriyaAndAnitaAreEmailed() {
        // given Priya's ticket assigned to Ravi, and Anita also handling Electrical

        // when
        deactivate(RAVI);

        // then
        var email = awaitEmail("Ticket #1 assigned");
        assertThat(email.to()).containsExactly("priya@example.com", "anita@example.com");
    }

    @Test
    @DisplayName("R1.5 — sends a copy to the administrator address")
    void givenPriyasTicketAssignedToRavi_whenRaviStartsWork_thenTheAdministratorGetsACopy() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, PRIYA, RAVI);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, RAVI));

        // then
        var email = awaitEmail("Ticket #1 is now In progress");
        assertThat(email.cc()).containsExactly(ADMIN_ADDRESS);
    }

    @Test
    @DisplayName("R1.6 — emails the administrator address alone when the only other person concerned is deactivated")
    void givenPriyaIsDeactivated_whenRaviMovesPriyasTicket_thenTheAdministratorAloneIsEmailed() {
        // given
        sql("update users set active = false where id = ?", PRIYA);
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, PRIYA, RAVI);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, RAVI));

        // then
        var email = awaitEmail("Ticket #1 is now In progress");
        assertThat(email.to()).containsExactly(ADMIN_ADDRESS);
        assertThat(email.cc()).isEmpty();
    }

    @Test
    @DisplayName("R1.6 — emails the administrator address alone about a new ticket without an assignee")
    void givenNobodyIsAssigned_whenPriyaRaisesATicket_thenTheAdministratorAloneIsEmailed() {
        // given
        var ticket = new TicketSnapshot(2L, "Lights flickering", OPEN, LOW, PRIYA, null);

        // when
        send(new TicketCreatedEvent(ticket, PRIYA));

        // then
        var email = awaitEmail("Ticket #2 created");
        assertThat(email.to()).containsExactly(ADMIN_ADDRESS);
        assertThat(email.cc()).isEmpty();
    }

    // R2: What the email says

    @Test
    @DisplayName("R2.1 — says who raised a new ticket")
    void givenPriyasNewTicketAssignedToAnita_whenItIsCreated_thenTheEmailSaysThatPriyaRaisedIt() {
        // given
        var ticket = new TicketSnapshot(2L, "Lights flickering", OPEN, LOW, PRIYA, ANITA);

        // when
        send(new TicketCreatedEvent(ticket, PRIYA));

        // then
        var email = awaitEmail("Ticket #2");
        assertThat(email.subject()).isEqualTo("Ticket #2 created: Lights flickering");
        assertThat(email.body())
                .contains("<html")
                .contains("<strong>Priya Nair</strong> raised a new ticket.")
                .doesNotContain("an administrator will assign it");
    }

    @Test
    @DisplayName("R2.2 — says that an administrator will assign a new ticket without an assignee")
    void givenNobodyIsAssigned_whenPriyaRaisesATicket_thenTheEmailSaysThatAnAdministratorWillAssignIt() {
        // given
        var ticket = new TicketSnapshot(2L, "Lights flickering", OPEN, LOW, PRIYA, null);

        // when
        send(new TicketCreatedEvent(ticket, PRIYA));

        // then
        var email = awaitEmail("Ticket #2 created");
        assertThat(email.body()).contains("Nobody handles its category yet, so an administrator will assign it.");
    }

    @Test
    @DisplayName("R2.3 — names the new and the previous assignee and who assigned the ticket")
    void givenPriyasTicketAssignedToRavi_whenTheAdminGivesItToAnita_thenTheEmailNamesAllThree() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, PRIYA, ANITA);

        // when
        send(new TicketAssignedEvent(ticket, RAVI, ADMIN));

        // then
        var email = awaitEmail("Ticket #1");
        assertThat(email.subject()).isEqualTo("Ticket #1 assigned: Power outage");
        assertThat(email.body())
                .contains("<strong>Anita Sharma</strong> (previously <span>Ravi Kumar</span>).")
                .contains("Changed by Administrator.");
    }

    @Test
    @DisplayName("R2.4 — says that the previous assignee of a ticket handed over was deactivated")
    void givenPriyasTicketAssignedToRavi_whenRaviIsDeactivated_thenTheEmailSaysWhyAnitaHasItNow() {
        // given Priya's ticket assigned to Ravi, and Anita also handling Electrical

        // when
        deactivate(RAVI);

        // then
        var email = awaitEmail("Ticket #1");
        assertThat(email.subject()).isEqualTo("Ticket #1 assigned: Power outage");
        assertThat(email.body())
                .contains("<strong>Anita Sharma</strong>")
                .contains("The previous assignee was deactivated, so the work was handed over.");
    }

    @Test
    @DisplayName("R2.5 — names the previous status and who moved the ticket")
    void givenPriyasOpenTicket_whenRaviStartsWork_thenTheEmailNamesTheStatusItHadAndRavi() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, PRIYA, RAVI);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, RAVI));

        // then
        var email = awaitEmail("Ticket #1");
        assertThat(email.subject()).isEqualTo("Ticket #1 is now In progress: Power outage");
        assertThat(email.body()).contains("moved from <strong>Open</strong>").contains("Changed by Ravi Kumar.");
    }

    @Test
    @DisplayName("R2.6 — names who updated the details")
    void givenPriyasTicket_whenTheAdminUpdatesIt_thenTheEmailNamesTheAdministrator() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage in B block", OPEN, CRITICAL, PRIYA, RAVI);

        // when
        send(new TicketUpdatedEvent(ticket, ADMIN));

        // then
        var email = awaitEmail("Ticket #1");
        assertThat(email.subject()).isEqualTo("Ticket #1 updated: Power outage in B block");
        assertThat(email.body()).contains("<strong>Administrator</strong> updated the ticket");
    }

    @Test
    @DisplayName("R2.7 — carries the comment and its author")
    void givenPriyasTicket_whenPriyaComments_thenTheEmailCarriesTheCommentAndPriyasName() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, PRIYA, RAVI);

        // when
        send(new TicketCommentAddedEvent(ticket, "Any update?", PRIYA));

        // then
        var email = awaitEmail("New comment");
        assertThat(email.subject()).isEqualTo("New comment on ticket #1: Power outage");
        assertThat(email.body())
                .contains("<strong>Priya Nair</strong> commented:")
                .contains("Any update?");
    }

    @Test
    @DisplayName("R2.8 — shows the ticket as it is now, with a link to it")
    void givenPriyasCriticalTicketInProgress_whenTheAdminUpdatesIt_thenTheEmailShowsItsDetailsAndALink() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, CRITICAL, PRIYA, RAVI);

        // when
        send(new TicketUpdatedEvent(ticket, ADMIN));

        // then
        var email = awaitEmail("Ticket #1 updated");
        assertThat(email.body())
                .contains("#1 Power outage", "In progress", "Critical", "Priya Nair", "Ravi Kumar")
                .contains("href=\"http://localhost:8080/tickets/1\"");
    }

    @Test
    @DisplayName("R2.8 — shows a ticket without an assignee as not assigned yet")
    void givenNobodyIsAssigned_whenTheAdminUpdatesPriyasTicket_thenTheEmailSaysNotAssignedYet() {
        // given
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, PRIYA, null);

        // when
        send(new TicketUpdatedEvent(ticket, ADMIN));

        // then
        var email = awaitEmail("Ticket #1 updated");
        assertThat(email.body()).contains("Not assigned yet");
    }

    // R3: When an email can't be sent

    @Test
    @DisplayName("R3.1 — tries three times more, after 1, 2 and 4 seconds")
    void givenTheMailServerRefusesThreeTimes_whenRaviStartsWork_thenTheFourthTryReachesPriya() {
        // given
        refusals.set(3);
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, PRIYA, RAVI);

        // when
        send(new TicketStatusChangedEvent(ticket, OPEN, RAVI));

        // then
        var email = awaitEmail("Ticket #1 is now In progress");
        assertThat(email.to()).containsExactly("priya@example.com");
        assertThat(secondsBetweenTries()).containsExactly(1L, 2L, 4L);
    }

    @Test
    @DisplayName("R3.2 — sets the event aside when the last try fails too")
    void givenTheMailServerStaysUnavailable_whenRaviStartsWork_thenTheEventIsSetAsideAfterFourTries() {
        // given
        amqpAdmin.purgeQueue(SET_ASIDE);
        refusals.set(Integer.MAX_VALUE);
        var ticket = new TicketSnapshot(1L, "Power outage", IN_PROGRESS, HIGH, PRIYA, RAVI);
        var event = new TicketStatusChangedEvent(ticket, OPEN, RAVI);

        // when
        send(event);

        // then
        assertThat(rabbitTemplate.receiveAndConvert(SET_ASIDE, 15_000)).isEqualTo(event);
        assertThat(tries).hasSize(4);
        assertThat(taken).isEmpty();
    }

    // R4: What the log says

    @Test
    @DisplayName("R4.1 — logs the ticket, the event and the number of addresses, but no address")
    void givenPriyasTicketAssignedToRavi_whenTheAdminUpdatesIt_thenTheLogCountsTheAddressesWithoutNamingThem(
            CapturedOutput log) {
        // given
        var before = log.getAll().length();
        var ticket = new TicketSnapshot(1L, "Power outage", OPEN, HIGH, PRIYA, RAVI);

        // when
        send(new TicketUpdatedEvent(ticket, ADMIN));

        // then
        awaitEmail("Ticket #1 updated");
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(log.getAll().substring(before))
                        .contains("Ticket #1: TicketUpdatedEvent emailed to 3 addresses"));
        assertThat(log.getAll().substring(before))
                .doesNotContain("priya@example.com", "ravi@example.com", ADMIN_ADDRESS);
    }

    // The vocabulary the tests above are written in

    /** Sends the event as the tickets component does once its change is committed. */
    void send(TicketEvent event) {
        rabbitTemplate.convertAndSend(TicketMessagingConfig.EXCHANGE, TicketMessagingConfig.routingKey(event), event);
    }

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

    /** The email the mail server took whose subject starts so, once it has. */
    Email awaitEmail(String subjectStart) {
        return await().atMost(Duration.ofSeconds(15))
                .until(
                        () -> taken.stream()
                                .filter(email -> email.subject().startsWith(subjectStart))
                                .findFirst()
                                .orElse(null),
                        email -> email != null);
    }

    List<Long> secondsBetweenTries() {
        return IntStream.range(1, tries.size())
                .mapToObj(i -> Duration.between(tries.get(i - 1), tries.get(i)).toSeconds())
                .toList();
    }

    void sql(String statement, Object... args) {
        tx.executeWithoutResult(s -> jdbcTemplate.update(statement, args));
    }
}
