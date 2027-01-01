package dev.sivalabs.helpdesk.tickets;

import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.CRITICAL;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.HIGH;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.LOW;
import static dev.sivalabs.helpdesk.tickets.entity.TicketPriority.MEDIUM;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.CLOSED;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.IN_PROGRESS;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.OPEN;
import static dev.sivalabs.helpdesk.tickets.entity.TicketStatus.RESOLVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.tickets.boundary.AllTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.Tickets;
import dev.sivalabs.helpdesk.tickets.control.AddCommentCmd;
import dev.sivalabs.helpdesk.tickets.control.CreateTicketCmd;
import dev.sivalabs.helpdesk.tickets.control.ImageUpload;
import dev.sivalabs.helpdesk.tickets.control.InvalidAssigneeException;
import dev.sivalabs.helpdesk.tickets.control.InvalidAttachmentException;
import dev.sivalabs.helpdesk.tickets.control.InvalidStatusTransitionException;
import dev.sivalabs.helpdesk.tickets.control.InvalidTicketCategoryException;
import dev.sivalabs.helpdesk.tickets.control.TicketFilter;
import dev.sivalabs.helpdesk.tickets.control.TicketMessagingConfig;
import dev.sivalabs.helpdesk.tickets.control.TicketNotFoundException;
import dev.sivalabs.helpdesk.tickets.control.TicketScope;
import dev.sivalabs.helpdesk.tickets.control.UpdateTicketCmd;
import dev.sivalabs.helpdesk.tickets.entity.AttachmentView;
import dev.sivalabs.helpdesk.tickets.entity.CommentView;
import dev.sivalabs.helpdesk.tickets.entity.TicketAssignedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCommentAddedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCreatedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.tickets.entity.TicketRange;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatusChangedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketSummary;
import dev.sivalabs.helpdesk.tickets.entity.TicketUpdatedEvent;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import org.apache.wicket.Page;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.rabbitmq.RabbitMQContainer;

/**
 * The tickets component's requirements (see its {@code package-info.java}), one or more tests each.
 *
 * <p>Every test starts with the seeded categories, all active; the administrator; two residents, Priya and Arjun; and
 * three staff members, Ravi, Anita and Kiran, who handle no category yet. Nobody is signed in and there are no
 * tickets, unless its given says otherwise.
 */
@Sql("/test-data.sql")
@RecordApplicationEvents
class TicketsTests extends BaseIT {
    static final SecurityUser ADMIN = new SecurityUser(1L, "Administrator", "admin@gmail.com", "x", Role.ROLE_ADMIN);
    static final SecurityUser PRIYA = new SecurityUser(900L, "Priya Nair", "priya@example.com", "x", Role.ROLE_USER);
    static final SecurityUser ARJUN = new SecurityUser(902L, "Arjun Reddy", "arjun@example.com", "x", Role.ROLE_USER);
    static final SecurityUser RAVI = new SecurityUser(901L, "Ravi Kumar", "ravi@example.com", "x", Role.ROLE_STAFF);
    static final SecurityUser ANITA = new SecurityUser(903L, "Anita Sharma", "anita@example.com", "x", Role.ROLE_STAFF);
    static final SecurityUser KIRAN = new SecurityUser(904L, "Kiran Das", "kiran@example.com", "x", Role.ROLE_STAFF);

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};

    static final String LASTING_QUEUE = "tickets-tests";

    /** What the table of the events to send calls the listener that sends them. */
    static final String THE_RELAY =
            "dev.sivalabs.helpdesk.tickets.boundary.TicketEventRelay.send(%s)".formatted(TicketEvent.class.getName());

    @Autowired
    Tickets tickets;

    @Autowired
    RabbitMQContainer rabbitMq;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    ApplicationEventPublisher publisher;

    @Autowired
    ApplicationEvents events;

    @Autowired
    EventPublicationRepository publications;

    @Autowired
    AmqpAdmin amqpAdmin;

    @Autowired
    RabbitTemplate rabbitTemplate;

    @AfterEach
    void removeTheLastingQueue() {
        amqpAdmin.deleteQueue(LASTING_QUEUE);
    }

    @BeforeEach
    void givenThePeople() {
        sql("""
                insert into users(id, email, password, name, role) values
                (900, 'priya@example.com', 'x', 'Priya Nair', 'ROLE_USER'),
                (902, 'arjun@example.com', 'x', 'Arjun Reddy', 'ROLE_USER'),
                (901, 'ravi@example.com', 'x', 'Ravi Kumar', 'ROLE_STAFF'),
                (903, 'anita@example.com', 'x', 'Anita Sharma', 'ROLE_STAFF'),
                (904, 'kiran@example.com', 'x', 'Kiran Das', 'ROLE_STAFF')
                """);
        SecurityContextHolder.clearContext();
        TestSecurityContextHolder.clearContext();
    }

    // R1: Create a ticket

    @Test
    @DisplayName("R1.1 — stores a resident's ticket as OPEN, raised by them, with its title and description trimmed")
    void givenAResident_whenTheyCreateATicketWithSpacesAround_thenItIsOpenRaisedByThemAndTrimmed() {
        // given
        signInAs(PRIYA);

        // when
        var id = tickets.createTicket(
                new CreateTicketCmd("  Kitchen sink leaking ", " Water under the sink. ", HIGH, plumbing(), 900L));

        // then
        var ticket = tickets.getTicket(id, ADMIN);
        assertThat(ticket.status()).isEqualTo(OPEN);
        assertThat(ticket.creatorName()).isEqualTo("Priya Nair");
        assertThat(ticket.title()).isEqualTo("Kitchen sink leaking");
        assertThat(ticket.description()).isEqualTo("Water under the sink.");
        assertThat(ticket.priority()).isEqualTo(HIGH);
        assertThat(ticket.categoryName()).isEqualTo("Plumbing");
    }

    @Test
    @DisplayName("R1.1 — stores an admin's ticket as OPEN, raised by them")
    void givenTheAdmin_whenTheyCreateATicket_thenItIsOpenRaisedByThem() {
        // given
        signInAs(ADMIN);

        // when
        var id =
                tickets.createTicket(new CreateTicketCmd("Gate stuck", "The main gate is stuck.", LOW, plumbing(), 1L));

        // then
        var ticket = tickets.getTicket(id, ADMIN);
        assertThat(ticket.status()).isEqualTo(OPEN);
        assertThat(ticket.creatorName()).isEqualTo("Administrator");
    }

    @Test
    @DisplayName("R1.2 — assigns a new ticket to the handler of its category with the fewest open tickets")
    void givenTwoPlumbersOneWithMoreOpenWork_whenATicketIsCreated_thenTheOtherOneGetsIt() {
        // given
        handles(RAVI, "Plumbing");
        handles(ANITA, "Plumbing");
        var first = raise(PRIYA, "First leak", "Plumbing");
        assertThat(tickets.getTicket(first, ADMIN).assigneeName()).isEqualTo("Ravi Kumar");

        // when
        var second = raise(PRIYA, "Second leak", "Plumbing");

        // then
        assertThat(tickets.getTicket(second, ADMIN).assigneeName()).isEqualTo("Anita Sharma");
    }

    @Test
    @DisplayName("R1.2 — counts only OPEN and IN_PROGRESS tickets as a handler's workload")
    void givenRavisTicketsAreResolvedAndAnitaHasAnOpenOne_whenATicketIsCreated_thenRaviGetsIt() {
        // given
        handles(RAVI, "Plumbing");
        handles(ANITA, "Plumbing");
        var ravis = raise(PRIYA, "First leak", "Plumbing");
        raise(PRIYA, "Second leak", "Plumbing");
        var ravisToo = raise(PRIYA, "Third leak", "Plumbing");
        setStatus(ravis, RESOLVED);
        setStatus(ravisToo, RESOLVED);

        // when
        var id = raise(PRIYA, "New leak", "Plumbing");

        // then
        assertThat(tickets.getTicket(id, ADMIN).assigneeName()).isEqualTo("Ravi Kumar");
    }

    @Test
    @DisplayName("R1.2 — on a tie, assigns a new ticket to the handler with the lowest id")
    void givenTwoIdlePlumbers_whenATicketIsCreated_thenTheOneWithTheLowerIdGetsIt() {
        // given
        handles(ANITA, "Plumbing");
        handles(RAVI, "Plumbing");

        // when
        var id = raise(PRIYA, "Leak", "Plumbing");

        // then
        assertThat(tickets.getTicket(id, ADMIN).assigneeName()).isEqualTo("Ravi Kumar");
    }

    @Test
    @DisplayName("R1.2 — never assigns a new ticket to an inactive handler")
    void givenTheIdlePlumberIsInactive_whenATicketIsCreated_thenTheActiveOneGetsIt() {
        // given
        handles(RAVI, "Plumbing");
        handles(ANITA, "Plumbing");
        sql("update users set active = false where id = 901");

        // when
        var id = raise(PRIYA, "Leak", "Plumbing");

        // then
        assertThat(tickets.getTicket(id, ADMIN).assigneeName()).isEqualTo("Anita Sharma");
    }

    @Test
    @DisplayName("R1.3 — leaves a new ticket unassigned when no active staff member handles its category")
    void givenNobodyHandlesElectrical_whenAnElectricalTicketIsCreated_thenItIsUnassigned() {
        // given
        handles(RAVI, "Plumbing");

        // when
        var id = raise(PRIYA, "No power", "Electrical");

        // then
        assertThat(tickets.getTicket(id, ADMIN).assignedTo()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
            nullValues = "null",
            value = {
                "a blank title,       ' ',  Details, MEDIUM, true,  title",
                "a blank description, Leak, ' ',     MEDIUM, true,  description",
                "no priority,         Leak, Details, null,   true,  priority",
                "no category,         Leak, Details, MEDIUM, false, categoryId"
            })
    @DisplayName("R1.4 — rejects a ticket with a blank title or description, or without priority or category")
    void givenAMissingValue_whenCreatingATicket_thenItIsRejectedForThatValue(
            String what,
            String title,
            String description,
            @Nullable TicketPriority priority,
            boolean withCategory,
            String rejected) {
        // given
        signInAs(PRIYA);
        var cmd = new CreateTicketCmd(title, description, priority, withCategory ? plumbing() : null, 900L);

        // when
        var rejection = catchRejection(() -> tickets.createTicket(cmd));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(rejected);
        assertThat(ticketCount()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"a title of 201 characters, 201, 10, title", "a description of 5001 characters, 10, 5001, description"})
    @DisplayName("R1.5 — rejects a title longer than 200 characters or a description longer than 5000")
    void givenATextOverItsMaximumLength_whenCreatingATicket_thenItIsRejectedForThatText(
            String what, int titleLength, int descriptionLength, String rejected) {
        // given
        signInAs(PRIYA);
        var cmd = new CreateTicketCmd("t".repeat(titleLength), "d".repeat(descriptionLength), MEDIUM, plumbing(), 900L);

        // when
        var rejection = catchRejection(() -> tickets.createTicket(cmd));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(rejected);
    }

    @Test
    @DisplayName("R1.6 — rejects a ticket in an inactive category")
    void givenAnInactiveCategory_whenCreatingATicketInIt_thenItIsRejected() {
        // given
        sql("update categories set active = false where name = 'Plumbing'");
        signInAs(PRIYA);

        // when
        var creating =
                (Runnable) () -> tickets.createTicket(new CreateTicketCmd("Leak", "Details", MEDIUM, plumbing(), 900L));

        // then
        assertThatThrownBy(creating::run).isInstanceOf(InvalidTicketCategoryException.class);
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R1.6 — rejects a ticket in an unknown category")
    void givenAnUnknownCategory_whenCreatingATicketInIt_thenItIsRejected() {
        // given
        signInAs(PRIYA);

        // when
        var creating =
                (Runnable) () -> tickets.createTicket(new CreateTicketCmd("Leak", "Details", MEDIUM, 999L, 900L));

        // then
        assertThatThrownBy(creating::run).isInstanceOf(InvalidTicketCategoryException.class);
    }

    @Test
    @DisplayName("R1.7 — refuses a ticket created by a staff member")
    void givenAStaffMemberSignedIn_whenTheyCreateATicket_thenTheyAreRefused() {
        // given
        signInAs(RAVI);

        // when
        var creating =
                (Runnable) () -> tickets.createTicket(new CreateTicketCmd("Leak", "Details", MEDIUM, plumbing(), 901L));

        // then
        assertThatThrownBy(creating::run).isInstanceOf(AccessDeniedException.class);
        assertThat(ticketCount()).isZero();
    }

    // R2: Images

    @Test
    @DisplayName("R2.1 — stores each image with its name and the type detected from its content")
    void givenAPngNamedLikeAJpegAndAJpeg_whenCreatingATicketWithThem_thenBothAreListedWithTheirRealTypes() {
        // given
        var images = List.of(new ImageUpload("tap.jpg", PNG), new ImageUpload("sink.jpeg", JPEG));

        // when
        var id = raiseWith(PRIYA, images);

        // then
        assertThat(tickets.findAttachments(id, PRIYA))
                .extracting(AttachmentView::fileName, AttachmentView::contentType, AttachmentView::sizeBytes)
                .containsExactly(
                        tuple("tap.jpg", "image/png", (long) PNG.length),
                        tuple("sink.jpeg", "image/jpeg", (long) JPEG.length));
        var first = tickets.findAttachments(id, PRIYA).getFirst();
        assertThat(tickets.getAttachment(id, first.id(), PRIYA).data()).isEqualTo(PNG);
    }

    @ParameterizedTest(name = "{0} is stored as {1}")
    @CsvSource({
        "../../photos/sink.png, sink.png",
        "'C:\\Users\\priya\\tap.png', tap.png",
        "'my \"tap\".png', my tap.png"
    })
    @DisplayName("R2.2 — keeps only the last part of an image's file name, without control characters or quotes")
    void givenAFileNameWithAPathOrQuotes_whenStoringTheImage_thenOnlyItsCleanNameIsKept(String sent, String stored) {
        // given
        var image = new ImageUpload(sent, PNG);

        // when
        var id = raiseWith(PRIYA, List.of(image));

        // then
        assertThat(tickets.findAttachments(id, PRIYA))
                .extracting(AttachmentView::fileName)
                .containsExactly(stored);
    }

    @Test
    @DisplayName("R2.2 — keeps at most 200 characters of an image's file name")
    void givenAFileNameOf300Characters_whenStoringTheImage_thenItsFirst200CharactersAreKept() {
        // given
        var image = new ImageUpload("a".repeat(296) + ".png", PNG);

        // when
        var id = raiseWith(PRIYA, List.of(image));

        // then
        assertThat(tickets.findAttachments(id, PRIYA))
                .extracting(AttachmentView::fileName)
                .containsExactly("a".repeat(200));
    }

    @Test
    @DisplayName("R2.3 — rejects a ticket with more than 3 images")
    void givenFourImages_whenCreatingATicketWithThem_thenItIsRejected() {
        // given
        var images = List.of(
                new ImageUpload("1.png", PNG),
                new ImageUpload("2.png", PNG),
                new ImageUpload("3.png", PNG),
                new ImageUpload("4.png", PNG));

        // when
        var creating = (Runnable) () -> raiseWith(PRIYA, images);

        // then
        assertThatThrownBy(creating::run)
                .isInstanceOf(InvalidAttachmentException.class)
                .hasMessage("Attach at most 3 images");
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R2.4 — rejects a ticket with an image larger than 5 MB")
    void givenAnImageOfOneByteOver5Megabytes_whenCreatingATicketWithIt_thenItIsRejected() {
        // given
        var large = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);

        // when
        var creating = (Runnable) () -> raiseWith(PRIYA, List.of(new ImageUpload("large.png", large)));

        // then
        assertThatThrownBy(creating::run)
                .isInstanceOf(InvalidAttachmentException.class)
                .hasMessage("large.png is larger than 5 MB");
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R2.5 — rejects a file that is not a PNG, JPEG, GIF or WebP image, whatever its name says")
    void givenATextFileNamedLikeAnImage_whenCreatingATicketWithIt_thenItIsRejected() {
        // given
        var text = new ImageUpload("notes.png", "just some text".getBytes(StandardCharsets.UTF_8));

        // when
        var creating = (Runnable) () -> raiseWith(PRIYA, List.of(text));

        // then
        assertThatThrownBy(creating::run)
                .isInstanceOf(InvalidAttachmentException.class)
                .hasMessage("notes.png is not a PNG, JPEG, GIF or WebP image");
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R2.6 — reports an image as not found to someone who may not view its ticket")
    void givenPriyasTicketWithAnImage_whenArjunAsksForTheImage_thenItIsNotFound() {
        // given
        var id = raiseWith(PRIYA, List.of(new ImageUpload("tap.png", PNG)));
        var image = tickets.findAttachments(id, PRIYA).getFirst();

        // when
        var asking = (Runnable) () -> tickets.getAttachment(id, image.id(), ARJUN);

        // then
        assertThatThrownBy(asking::run).isInstanceOf(TicketNotFoundException.class);
        assertThatThrownBy(() -> tickets.findAttachments(id, ARJUN)).isInstanceOf(TicketNotFoundException.class);
    }

    @Test
    @DisplayName("R2.6 — serves an image's address to the raiser and answers 404 to anyone else")
    void givenPriyasTicketWithAnImage_whenPriyaAndArjunOpenItsAddress_thenOnlyPriyaGetsIt() {
        // given
        var id = raiseWith(PRIYA, List.of(new ImageUpload("tap.png", PNG)));
        var image = tickets.findAttachments(id, PRIYA).getFirst();
        var address = "/tickets/" + id + "/attachments/" + image.id();

        // when
        var forPriya = mvc.get().uri(address).with(user(PRIYA));
        var forArjun = mvc.get().uri(address).with(user(ARJUN));

        // then
        assertThat(forPriya).hasStatusOk().hasContentType("image/png").body().isEqualTo(PNG);
        assertThat(forArjun).hasStatus(404);
    }

    // R3: Lists

    @Test
    @DisplayName("R3.1 — lists a resident the tickets they raised, and only those")
    void givenTicketsByPriyaAndArjun_whenPriyaListsHerTickets_thenOnlyHersAreListed() {
        // given
        raise(PRIYA, "Priya's leak", "Plumbing");
        raise(ARJUN, "Arjun's leak", "Plumbing");

        // when
        var listed = tickets.findTickets(TicketScope.RAISED_BY, 900L, null, firstPage());

        // then
        assertThat(titles(listed.tickets())).containsExactly("Priya's leak");
    }

    @Test
    @DisplayName("R3.2 — lists a staff member the tickets assigned to them, and only those")
    void givenTicketsForRaviAndAnita_whenRaviListsHisTickets_thenOnlyHisAreListed() {
        // given
        handles(RAVI, "Plumbing");
        handles(ANITA, "Electrical");
        raise(PRIYA, "Leak", "Plumbing");
        raise(PRIYA, "No power", "Electrical");

        // when
        var listed = tickets.findTickets(TicketScope.ASSIGNED_TO, 901L, null, firstPage());

        // then
        assertThat(titles(listed.tickets())).containsExactly("Leak");
    }

    @Test
    @DisplayName("R3.3 — lists an admin every ticket")
    void givenTicketsByTwoResidents_whenTheAdminListsAllTickets_thenBothAreListed() {
        // given
        raise(PRIYA, "Priya's leak", "Plumbing");
        raise(ARJUN, "Arjun's leak", "Plumbing");
        signInAs(ADMIN);

        // when
        var listed = tickets.findAllTickets(noFilter(), firstPage());

        // then
        assertThat(titles(listed.tickets())).containsExactlyInAnyOrder("Priya's leak", "Arjun's leak");
    }

    @Test
    @DisplayName("R3.4 — lists tickets newest first")
    void givenThreeTicketsCreatedOnDifferentDays_whenListingThem_thenTheNewestComesFirst() {
        // given
        createdDaysAgo(raise(PRIYA, "Two days old", "Plumbing"), 2);
        createdDaysAgo(raise(PRIYA, "Today", "Plumbing"), 0);
        createdDaysAgo(raise(PRIYA, "Five days old", "Plumbing"), 5);

        // when
        var listed = tickets.findTickets(TicketScope.RAISED_BY, 900L, null, firstPage());

        // then
        assertThat(titles(listed.tickets())).containsExactly("Today", "Two days old", "Five days old");
    }

    @Test
    @DisplayName("R3.4 — lists tickets by title when asked, ignoring a column it can't sort by")
    void givenThreeTickets_whenListingThemByTitleAndByDescription_thenTheFirstIsByTitleTheOtherNewestFirst() {
        // given
        createdDaysAgo(raise(PRIYA, "Broken tap", "Plumbing"), 1);
        createdDaysAgo(raise(PRIYA, "Water leak", "Plumbing"), 0);
        createdDaysAgo(raise(PRIYA, "Clogged drain", "Plumbing"), 2);

        // when
        var byTitle = tickets.findTickets(TicketScope.RAISED_BY, 900L, null, sortedBy("title"));
        var byDescription = tickets.findTickets(TicketScope.RAISED_BY, 900L, null, sortedBy("description"));

        // then
        assertThat(titles(byTitle.tickets())).containsExactly("Broken tap", "Clogged drain", "Water leak");
        assertThat(titles(byDescription.tickets())).containsExactly("Water leak", "Broken tap", "Clogged drain");
    }

    @Test
    @DisplayName("R3.4 — lists 20 tickets to a page")
    void given21Tickets_whenTheAdminOpensAllTicketsAndItsSecondPage_thenTheOldestIsAloneOnTheSecond(
            WicketTester tester) {
        // given
        for (int day = 21; day >= 1; day--) {
            createdDaysAgo(raise(PRIYA, "Ticket %02d".formatted(22 - day), "Plumbing"), day);
        }

        // when
        var firstPage = render(tester, ADMIN, AllTicketsPage.class, new PageParameters());
        var secondPage = render(tester, ADMIN, AllTicketsPage.class, new PageParameters().set("page", 1));

        // then
        assertThat(firstPage).contains(">Ticket 21<", ">Ticket 02<").doesNotContain(">Ticket 01<");
        assertThat(secondPage).contains(">Ticket 01<").doesNotContain(">Ticket 02<");
    }

    @Test
    @DisplayName(
            "R3.5 — lists each ticket with its category, raiser and assignee by name, an inactive category labelled")
    void givenATicketInACategoryDeactivatedSince_whenListingIt_thenItShowsTheNamesAndTheLabel() {
        // given
        handles(RAVI, "Plumbing");
        raise(PRIYA, "Leak", "Plumbing");
        sql("update categories set active = false where name = 'Plumbing'");
        signInAs(ADMIN);

        // when
        var listed = tickets.findAllTickets(noFilter(), firstPage());

        // then
        assertThat(listed.tickets()).singleElement().satisfies(ticket -> {
            assertThat(ticket.categoryName()).isEqualTo("Plumbing (inactive)");
            assertThat(ticket.creatorName()).isEqualTo("Priya Nair");
            assertThat(ticket.assigneeName()).isEqualTo("Ravi Kumar");
        });
    }

    @Test
    @DisplayName("R3.6 — lists a resident only their tickets in the status they choose")
    void givenPriyasOpenAndResolvedTickets_whenSheChoosesResolved_thenOnlyTheResolvedOneIsListed() {
        // given
        raise(PRIYA, "Still open", "Plumbing");
        setStatus(raise(PRIYA, "Fixed", "Plumbing"), RESOLVED);
        setStatus(raise(ARJUN, "Arjun's fixed", "Plumbing"), RESOLVED);

        // when
        var listed = tickets.findTickets(TicketScope.RAISED_BY, 900L, RESOLVED, firstPage());

        // then
        assertThat(titles(listed.tickets())).containsExactly("Fixed");
    }

    @Test
    @DisplayName("R3.6 — counts a staff member's tickets in every status, zero included")
    void givenRavisOpenAndInProgressTickets_whenCountingThem_thenEveryStatusHasItsCount() {
        // given
        handles(RAVI, "Plumbing");
        raise(PRIYA, "Open one", "Plumbing");
        raise(PRIYA, "Open two", "Plumbing");
        setStatus(raise(PRIYA, "Started", "Plumbing"), IN_PROGRESS);

        // when
        var counts = tickets.countByStatus(TicketScope.ASSIGNED_TO, 901L);

        // then
        assertThat(counts)
                .containsEntry(OPEN, 2L)
                .containsEntry(IN_PROGRESS, 1L)
                .containsEntry(RESOLVED, 0L)
                .containsEntry(CLOSED, 0L);
    }

    @Test
    @DisplayName("R3.7 — lists an admin the tickets that match every filter chosen")
    void givenTicketsOfDifferentStatusPriorityAndCategory_whenTheAdminFilters_thenOnlyTheMatchingOnesAreListed() {
        // given
        handles(RAVI, "Plumbing");
        raise(PRIYA, "Plumbing, high", "Plumbing", HIGH);
        raise(PRIYA, "Plumbing, low", "Plumbing", LOW);
        raise(PRIYA, "Electrical, high", "Electrical", HIGH);
        setStatus(raise(PRIYA, "Plumbing, high, resolved", "Plumbing", HIGH), RESOLVED);
        signInAs(ADMIN);

        // when
        var highOpenPlumbing =
                tickets.findAllTickets(new TicketFilter(OPEN, HIGH, plumbing(), null, false), firstPage());
        var ravis = tickets.findAllTickets(new TicketFilter(null, null, null, 901L, false), firstPage());
        var unassigned = tickets.findAllTickets(new TicketFilter(null, null, null, null, true), firstPage());

        // then
        assertThat(titles(highOpenPlumbing.tickets())).containsExactly("Plumbing, high");
        assertThat(titles(ravis.tickets()))
                .containsExactlyInAnyOrder("Plumbing, high", "Plumbing, low", "Plumbing, high, resolved");
        assertThat(titles(unassigned.tickets())).containsExactly("Electrical, high");
    }

    @Test
    @DisplayName("R3.8 — ignores filter values it doesn't know")
    void givenTwoTickets_whenTheAdminFiltersByUnknownValues_thenBothAreListed() {
        // given
        raise(PRIYA, "Leak", "Plumbing");
        raise(PRIYA, "No power", "Electrical");
        signInAs(ADMIN);

        // when
        var filter = TicketFilter.parse("SOMEDAY", "URGENT", "plumbing", "ravi");
        var listed = tickets.findAllTickets(filter, firstPage());

        // then
        assertThat(filter.isActive()).isFalse();
        assertThat(titles(listed.tickets())).containsExactlyInAnyOrder("Leak", "No power");
    }

    @Test
    @DisplayName("R3.8 — ignores a status it doesn't know in a resident's list")
    void givenPriyasOpenAndResolvedTickets_whenSheOpensHerListWithAnUnknownStatus_thenBothAreListed() {
        // given
        raise(PRIYA, "Still open", "Plumbing");
        setStatus(raise(PRIYA, "Fixed", "Plumbing"), RESOLVED);

        // when
        var response = mvc.get().uri("/tickets/mine?status=SOMEDAY").with(user(PRIYA));

        // then
        assertThat(response).hasStatusOk().bodyText().contains(">Still open<", ">Fixed<");
    }

    @ParameterizedTest(name = "{1} opens {0}")
    @CsvSource({
        "/tickets/mine, Ravi",
        "/tickets/mine, Administrator",
        "/tickets/assigned, Priya",
        "/tickets/assigned, Administrator",
        "/tickets, Priya",
        "/tickets, Ravi"
    })
    @DisplayName("R3.9 — refuses each list to anyone it isn't for")
    void givenSomeoneTheListIsNotFor_whenTheyOpenIt_thenAccessIsRefused(String list, String who) {
        // given
        var user = switch (who) {
            case "Priya" -> PRIYA;
            case "Ravi" -> RAVI;
            default -> ADMIN;
        };

        // when
        var response = mvc.get().uri(list).with(user(user));

        // then
        assertThat(response).hasStatus(403);
    }

    // R4: View a ticket

    @Test
    @DisplayName("R4.1 — shows a ticket with its names to its raiser, its assignee and the admin")
    void givenPriyasTicketAssignedToRavi_whenEachOfThemViewsIt_thenTheySeeItWithTheNames() {
        // given
        handles(RAVI, "Plumbing");
        var id = raise(PRIYA, "Leak", "Plumbing");

        // when
        var seen = List.of(tickets.getTicket(id, PRIYA), tickets.getTicket(id, RAVI), tickets.getTicket(id, ADMIN));

        // then
        assertThat(seen).allSatisfy(ticket -> {
            assertThat(ticket.title()).isEqualTo("Leak");
            assertThat(ticket.categoryName()).isEqualTo("Plumbing");
            assertThat(ticket.creatorName()).isEqualTo("Priya Nair");
            assertThat(ticket.assigneeName()).isEqualTo("Ravi Kumar");
        });
    }

    @Test
    @DisplayName("R4.2 — reports a ticket as not found to another resident and to another staff member")
    void givenPriyasTicketAssignedToRavi_whenArjunOrAnitaAskForIt_thenItIsNotFound() {
        // given
        handles(RAVI, "Plumbing");
        var id = raise(PRIYA, "Leak", "Plumbing");

        // when
        var askedByArjun = (Runnable) () -> tickets.getTicket(id, ARJUN);
        var askedByAnita = (Runnable) () -> tickets.getTicket(id, ANITA);

        // then
        assertThatThrownBy(askedByArjun::run).isInstanceOf(TicketNotFoundException.class);
        assertThatThrownBy(askedByAnita::run).isInstanceOf(TicketNotFoundException.class);
        assertThat(mvc.get().uri("/tickets/" + id).with(user(ARJUN))).hasStatus(404);
    }

    @Test
    @DisplayName("R4.3 — reports a ticket that does not exist as not found")
    void givenNoTickets_whenTheAdminOpensTicket999_thenItIsNotFound() {
        // given no tickets

        // when
        var response = mvc.get().uri("/tickets/999").with(user(ADMIN));

        // then
        assertThatThrownBy(() -> tickets.getTicket(999L, ADMIN)).isInstanceOf(TicketNotFoundException.class);
        assertThat(response).hasStatus(404);
    }

    // R5: Status workflow

    @Test
    @DisplayName("R5.1 — lets the assigned staff member move a ticket from OPEN through to CLOSED")
    void givenRavisOpenTicket_whenHeMovesItStepByStep_thenItEndsClosed() {
        // given
        var id = raiseFor(RAVI);

        // when
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);
        tickets.changeStatus(id, IN_PROGRESS, RESOLVED, RAVI);
        tickets.changeStatus(id, RESOLVED, CLOSED, RAVI);

        // then
        assertThat(tickets.getTicket(id, ADMIN).status()).isEqualTo(CLOSED);
    }

    @Test
    @DisplayName("R5.1 — lets the admin move a ticket back: IN_PROGRESS to OPEN, RESOLVED to IN_PROGRESS")
    void givenATicketInProgress_whenTheAdminMovesItBackAndForth_thenEachMoveIsStored() {
        // given
        var id = raiseFor(RAVI);
        tickets.changeStatus(id, OPEN, IN_PROGRESS, ADMIN);

        // when
        tickets.changeStatus(id, IN_PROGRESS, OPEN, ADMIN);
        var reopened = tickets.getTicket(id, ADMIN).status();
        tickets.changeStatus(id, OPEN, IN_PROGRESS, ADMIN);
        tickets.changeStatus(id, IN_PROGRESS, RESOLVED, ADMIN);
        tickets.changeStatus(id, RESOLVED, IN_PROGRESS, ADMIN);

        // then
        assertThat(reopened).isEqualTo(OPEN);
        assertThat(tickets.getTicket(id, ADMIN).status()).isEqualTo(IN_PROGRESS);
    }

    @Test
    @DisplayName("R5.2 — records when a ticket was resolved and when it was closed")
    void givenATicketInProgress_whenItIsResolvedAndClosed_thenBothTimesAreRecorded() {
        // given
        var id = raiseFor(RAVI);
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);

        // when
        tickets.changeStatus(id, IN_PROGRESS, RESOLVED, RAVI);
        var resolved = tickets.getTicket(id, ADMIN);
        tickets.changeStatus(id, RESOLVED, CLOSED, RAVI);
        var closed = tickets.getTicket(id, ADMIN);

        // then
        assertThat(resolved.resolvedAt()).isNotNull();
        assertThat(resolved.closedAt()).isNull();
        assertThat(closed.resolvedAt()).isEqualTo(resolved.resolvedAt());
        assertThat(closed.closedAt()).isNotNull();
    }

    @Test
    @DisplayName("R5.3 — clears when a ticket was resolved when it is reopened")
    void givenAResolvedTicket_whenItIsReopened_thenItHasNoResolutionTime() {
        // given
        var id = raiseFor(RAVI);
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);
        tickets.changeStatus(id, IN_PROGRESS, RESOLVED, RAVI);

        // when
        tickets.changeStatus(id, RESOLVED, IN_PROGRESS, RAVI);

        // then
        assertThat(tickets.getTicket(id, ADMIN).resolvedAt()).isNull();
    }

    @Test
    @DisplayName("R5.3 — clears when a ticket was resolved when it moves to OPEN")
    void givenATicketResolvedOnceAndReopened_whenItMovesBackToOpen_thenItHasNoResolutionTime() {
        // given
        var id = raiseFor(RAVI);
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);
        sql("update tickets set resolved_at = now() where id = ?", id);

        // when
        tickets.changeStatus(id, IN_PROGRESS, OPEN, RAVI);

        // then
        assertThat(tickets.getTicket(id, ADMIN).resolvedAt()).isNull();
    }

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({"OPEN, RESOLVED", "OPEN, CLOSED", "IN_PROGRESS, CLOSED", "CLOSED, OPEN", "CLOSED, IN_PROGRESS"})
    @DisplayName("R5.4 — rejects a move that is not to a next status")
    void givenATicketInAStatus_whenItIsMovedToAStatusThatIsNotNext_thenTheMoveIsRejected(
            TicketStatus from, TicketStatus to) {
        // given
        var id = raiseFor(RAVI);
        setStatus(id, from);

        // when
        var moving = (Runnable) () -> tickets.changeStatus(id, from, to, ADMIN);

        // then
        assertThatThrownBy(moving::run).isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(tickets.getTicket(id, ADMIN).status()).isEqualTo(from);
    }

    @Test
    @DisplayName("R5.5 — rejects a move from a status the ticket is no longer in")
    void givenRaviStartedTheTicket_whenTheAdminStartsItFromTheOpenStatusTheySaw_thenTheMoveIsRejected() {
        // given
        var id = raiseFor(RAVI);
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);

        // when
        var moving = (Runnable) () -> tickets.changeStatus(id, OPEN, IN_PROGRESS, ADMIN);

        // then
        assertThatThrownBy(moving::run)
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessage("Ticket #" + id + " is now In progress; review it and try again");
    }

    @Test
    @DisplayName("R5.6 — refuses a move by the raiser and reports the ticket as not found to another staff member")
    void givenPriyasTicketAssignedToRavi_whenPriyaOrAnitaMoveIt_thenTheyAreRefused() {
        // given
        var id = raiseFor(RAVI);

        // when
        var movedByPriya = (Runnable) () -> tickets.changeStatus(id, OPEN, IN_PROGRESS, PRIYA);
        var movedByAnita = (Runnable) () -> tickets.changeStatus(id, OPEN, IN_PROGRESS, ANITA);

        // then
        assertThatThrownBy(movedByPriya::run).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(movedByAnita::run).isInstanceOf(TicketNotFoundException.class);
        assertThat(tickets.getTicket(id, ADMIN).status()).isEqualTo(OPEN);
    }

    // R6: Assign a ticket

    @Test
    @DisplayName("R6.1 — lets the admin assign a ticket to an active staff member outside its category")
    void givenRavisPlumbingTicket_whenTheAdminAssignsItToAnitaWhoDoesNotHandlePlumbing_thenAnitaHasIt() {
        // given
        var id = raiseFor(RAVI);
        signInAs(ADMIN);

        // when
        var changed = tickets.assignTicket(id, 903L);

        // then
        assertThat(changed).isTrue();
        assertThat(tickets.getTicket(id, ADMIN).assigneeName()).isEqualTo("Anita Sharma");
    }

    @Test
    @DisplayName("R6.2 — changes nothing when a ticket is assigned to the staff member it already has")
    void givenRavisTicket_whenTheAdminAssignsItToRaviAgain_thenNothingChanges() {
        // given
        var id = raiseFor(RAVI);
        var before = tickets.getTicket(id, ADMIN);
        signInAs(ADMIN);

        // when
        var changed = tickets.assignTicket(id, 901L);

        // then
        assertThat(changed).isFalse();
        assertThat(tickets.getTicket(id, ADMIN)).isEqualTo(before);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"an inactive staff member, 903", "a resident, 902", "nobody, 999"})
    @DisplayName("R6.3 — rejects an assignee who is not an active staff member")
    void givenSomeoneWhoIsNotActiveStaff_whenTheAdminAssignsATicketToThem_thenTheAssignmentIsRejected(
            String who, long assignee) {
        // given
        var id = raiseFor(RAVI);
        sql("update users set active = false where id = 903");
        signInAs(ADMIN);

        // when
        var assigning = (Runnable) () -> tickets.assignTicket(id, assignee);

        // then
        assertThatThrownBy(assigning::run).isInstanceOf(InvalidAssigneeException.class);
        assertThat(tickets.getTicket(id, ADMIN).assigneeName()).isEqualTo("Ravi Kumar");
    }

    @Test
    @DisplayName("R6.4 — rejects assigning a closed ticket")
    void givenAClosedTicket_whenTheAdminAssignsIt_thenTheAssignmentIsRejected() {
        // given
        var id = raiseFor(RAVI);
        setStatus(id, CLOSED);
        signInAs(ADMIN);

        // when
        var assigning = (Runnable) () -> tickets.assignTicket(id, 903L);

        // then
        assertThatThrownBy(assigning::run).isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(tickets.getTicket(id, ADMIN).assigneeName()).isEqualTo("Ravi Kumar");
    }

    @Test
    @DisplayName("R6.5 — refuses an assignment by anyone but the admin")
    void givenRavisTicket_whenRaviAssignsItToAnita_thenHeIsRefused() {
        // given
        var id = raiseFor(RAVI);
        signInAs(RAVI);

        // when
        var assigning = (Runnable) () -> tickets.assignTicket(id, 903L);

        // then
        assertThatThrownBy(assigning::run).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R6.6 — reports assigning a ticket that does not exist as not found")
    void givenNoTickets_whenTheAdminAssignsTicket999_thenItIsNotFound() {
        // given
        signInAs(ADMIN);

        // when
        var assigning = (Runnable) () -> tickets.assignTicket(999L, 901L);

        // then
        assertThatThrownBy(assigning::run).isInstanceOf(TicketNotFoundException.class);
    }

    // R7: Update a ticket

    @Test
    @DisplayName("R7.1 — stores the admin's changes trimmed, keeping the ticket's status and assignee")
    void givenRavisTicketInProgress_whenTheAdminChangesItsDetails_thenTheyAreStoredAndTheRestKept() {
        // given
        var id = raiseFor(RAVI);
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);
        signInAs(ADMIN);

        // when
        tickets.updateTicket(
                new UpdateTicketCmd(id, " Burst pipe ", " Pipe burst in B block. ", CRITICAL, electrical()));

        // then
        var ticket = tickets.getTicket(id, ADMIN);
        assertThat(ticket.title()).isEqualTo("Burst pipe");
        assertThat(ticket.description()).isEqualTo("Pipe burst in B block.");
        assertThat(ticket.priority()).isEqualTo(CRITICAL);
        assertThat(ticket.categoryName()).isEqualTo("Electrical");
        assertThat(ticket.status()).isEqualTo(IN_PROGRESS);
        assertThat(ticket.assigneeName()).isEqualTo("Ravi Kumar");
    }

    @Test
    @DisplayName("R7.2 — lets a ticket keep a category deactivated since")
    void givenATicketInACategoryDeactivatedSince_whenTheAdminChangesItsTitle_thenItKeepsTheCategory() {
        // given
        var id = raiseFor(RAVI);
        sql("update categories set active = false where name = 'Plumbing'");
        signInAs(ADMIN);

        // when
        tickets.updateTicket(new UpdateTicketCmd(id, "Leak, again", "Details", MEDIUM, plumbing()));

        // then
        var ticket = tickets.getTicket(id, ADMIN);
        assertThat(ticket.title()).isEqualTo("Leak, again");
        assertThat(ticket.categoryName()).isEqualTo("Plumbing (inactive)");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"an inactive category, Electrical", "an unknown category, Nowhere"})
    @DisplayName("R7.3 — rejects moving a ticket to an unknown or inactive category")
    void givenACategoryThatTakesNoTickets_whenTheAdminMovesATicketToIt_thenTheUpdateIsRejected(
            String what, String category) {
        // given
        var id = raiseFor(RAVI);
        sql("update categories set active = false where name = 'Electrical'");
        signInAs(ADMIN);
        var categoryId = category.equals("Nowhere") ? 999L : electrical();

        // when
        var updating =
                (Runnable) () -> tickets.updateTicket(new UpdateTicketCmd(id, "Leak", "Details", MEDIUM, categoryId));

        // then
        assertThatThrownBy(updating::run).isInstanceOf(InvalidTicketCategoryException.class);
        assertThat(tickets.getTicket(id, ADMIN).categoryName()).isEqualTo("Plumbing");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
            nullValues = "null",
            value = {
                "a blank title,             ' ',  Details, MEDIUM, true,  title",
                "a blank description,       Leak, ' ',     MEDIUM, true,  description",
                "no priority,               Leak, Details, null,   true,  priority",
                "no category,               Leak, Details, MEDIUM, false, categoryId",
                "a title of 201 characters, LONG, Details, MEDIUM, true,  title"
            })
    @DisplayName("R7.4 — rejects an update that breaks a rule of R1.4 or R1.5")
    void givenAnInvalidValue_whenTheAdminUpdatesATicket_thenTheUpdateIsRejectedForThatValue(
            String what,
            String title,
            String description,
            @Nullable TicketPriority priority,
            boolean withCategory,
            String rejected) {
        // given
        var id = raiseFor(RAVI);
        signInAs(ADMIN);
        var cmd = new UpdateTicketCmd(
                id,
                title.equals("LONG") ? "t".repeat(201) : title,
                description,
                priority,
                withCategory ? plumbing() : null);

        // when
        var rejection = catchRejection(() -> tickets.updateTicket(cmd));

        // then
        assertThat(rejectedValues(rejection)).containsExactly(rejected);
        assertThat(tickets.getTicket(id, ADMIN).title()).isEqualTo("Leak");
    }

    @Test
    @DisplayName("R7.5 — refuses an update by anyone but the admin")
    void givenRavisTicket_whenRaviUpdatesIt_thenHeIsRefused() {
        // given
        var id = raiseFor(RAVI);
        signInAs(RAVI);

        // when
        var updating =
                (Runnable) () -> tickets.updateTicket(new UpdateTicketCmd(id, "Other", "Details", MEDIUM, plumbing()));

        // then
        assertThatThrownBy(updating::run).isInstanceOf(AccessDeniedException.class);
        assertThat(mvc.get().uri("/tickets/" + id + "/edit").with(user(RAVI))).hasStatus(403);
    }

    @Test
    @DisplayName("R7.6 — reports updating a ticket that does not exist as not found")
    void givenNoTickets_whenTheAdminUpdatesTicket999_thenItIsNotFound() {
        // given
        signInAs(ADMIN);

        // when
        var updating =
                (Runnable) () -> tickets.updateTicket(new UpdateTicketCmd(999L, "Leak", "Details", MEDIUM, plumbing()));

        // then
        assertThatThrownBy(updating::run).isInstanceOf(TicketNotFoundException.class);
        assertThat(mvc.get().uri("/tickets/999/edit").with(user(ADMIN))).hasStatus(404);
    }

    @ParameterizedTest(name = "description saved as \"{0}\"")
    @ValueSource(strings = {"Drips.\nDay and night.", " Drips.\nDay and night. ", "Drips.\r\nDay and night."})
    @DisplayName("R7.7 — changes and publishes nothing when only surrounding whitespace or line endings differ")
    void givenATicketWithATwoLineDescription_whenTheAdminSavesTheSameDetails_thenNothingChanges(String description) {
        // given
        signInAs(PRIYA);
        var id = tickets.createTicket(
                new CreateTicketCmd("Leak", "Drips.\nDay and night.", MEDIUM, plumbing(), PRIYA.getId()));
        signInAs(ADMIN);

        // when
        tickets.updateTicket(new UpdateTicketCmd(id, " Leak ", description, MEDIUM, plumbing()));

        // then
        assertThat(events.stream(TicketUpdatedEvent.class)).isEmpty();
        assertThat(tickets.getTicket(id, ADMIN).description()).isEqualTo("Drips.\nDay and night.");
    }

    // R8: Comments

    @Test
    @DisplayName("R8.1 — adds the comments of the raiser, the assignee and the admin, trimmed, oldest first")
    void givenRavisTicket_whenPriyaRaviAndTheAdminComment_thenTheThreadListsThemInOrderWithPriyasMarked() {
        // given
        var id = raiseFor(RAVI);

        // when
        tickets.addComment(new AddCommentCmd(id, 900L, " Any update? "), PRIYA);
        tickets.addComment(new AddCommentCmd(id, 901L, "On my way."), RAVI);
        tickets.addComment(new AddCommentCmd(id, 1L, "Thanks, Ravi."), ADMIN);

        // then
        assertThat(tickets.findComments(id, PRIYA))
                .extracting(CommentView::authorName, CommentView::content, CommentView::byRaiser)
                .containsExactly(
                        tuple("Priya Nair", "Any update?", true),
                        tuple("Ravi Kumar", "On my way.", false),
                        tuple("Administrator", "Thanks, Ravi.", false));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"a blank comment, ' '", "a comment of 2001 characters, LONG"})
    @DisplayName("R8.2 — rejects a blank comment and one longer than 2000 characters")
    void givenAnInvalidComment_whenPriyaPostsIt_thenItIsRejected(String what, String content) {
        // given
        var id = raiseFor(RAVI);
        var comment = new AddCommentCmd(id, 900L, content.equals("LONG") ? "c".repeat(2001) : content);

        // when
        var rejection = catchRejection(() -> tickets.addComment(comment, PRIYA));

        // then
        assertThat(rejectedValues(rejection)).containsExactly("content");
        assertThat(tickets.findComments(id, PRIYA)).isEmpty();
    }

    @Test
    @DisplayName("R8.3 — rejects a comment on a closed ticket")
    void givenAClosedTicket_whenPriyaCommentsOnIt_thenTheCommentIsRejected() {
        // given
        var id = raiseFor(RAVI);
        setStatus(id, CLOSED);

        // when
        var commenting = (Runnable) () -> tickets.addComment(new AddCommentCmd(id, 900L, "Thanks!"), PRIYA);

        // then
        assertThatThrownBy(commenting::run).isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(tickets.findComments(id, PRIYA)).isEmpty();
    }

    @Test
    @DisplayName("R8.4 — reports the ticket as not found to anyone else who comments on it or asks for its comments")
    void givenPriyasTicketAssignedToRavi_whenArjunCommentsOrAnitaReadsTheComments_thenTheTicketIsNotFound() {
        // given
        var id = raiseFor(RAVI);

        // when
        var commenting = (Runnable) () -> tickets.addComment(new AddCommentCmd(id, 902L, "Me too"), ARJUN);
        var reading = (Runnable) () -> tickets.findComments(id, ANITA);

        // then
        assertThatThrownBy(commenting::run).isInstanceOf(TicketNotFoundException.class);
        assertThatThrownBy(reading::run).isInstanceOf(TicketNotFoundException.class);
        assertThat(tickets.findComments(id, PRIYA)).isEmpty();
    }

    // R9: Hand over a deactivated staff member's tickets

    @Test
    @DisplayName("R9.1 — spreads a deactivated staff member's open tickets over the other handlers, as for new tickets")
    void givenRaviWithThreeOpenTicketsAndTwoOtherPlumbers_whenRaviIsDeactivated_thenTheTicketsAreSpreadOverThem() {
        // given
        handles(RAVI, "Plumbing");
        var first = raise(PRIYA, "First", "Plumbing");
        var second = raise(PRIYA, "Second", "Plumbing");
        var third = raise(PRIYA, "Third", "Plumbing");
        tickets.changeStatus(third, OPEN, IN_PROGRESS, RAVI);
        handles(ANITA, "Plumbing");
        handles(KIRAN, "Plumbing");

        // when
        deactivate(RAVI);

        // then
        assertThat(List.of(first, second, third))
                .extracting(id -> tickets.getTicket(id, ADMIN).assigneeName())
                .containsExactly("Anita Sharma", "Kiran Das", "Anita Sharma");
    }

    @Test
    @DisplayName("R9.2 — leaves a ticket unassigned when no other active staff member handles its category")
    void givenRaviIsTheOnlyPlumber_whenHeIsDeactivated_thenHisOpenTicketIsUnassigned() {
        // given
        var id = raiseFor(RAVI);

        // when
        deactivate(RAVI);

        // then
        assertThat(tickets.getTicket(id, ADMIN).assignedTo()).isNull();
    }

    @Test
    @DisplayName("R9.3 — leaves a deactivated staff member's resolved and closed tickets assigned to them")
    void givenRavisResolvedAndClosedTickets_whenHeIsDeactivated_thenTheyStayHis() {
        // given
        var resolved = raiseFor(RAVI);
        setStatus(resolved, RESOLVED);
        var closed = raise(PRIYA, "Other leak", "Plumbing");
        setStatus(closed, CLOSED);
        handles(ANITA, "Plumbing");

        // when
        deactivate(RAVI);

        // then
        assertThat(tickets.getTicket(resolved, ADMIN).assignedTo()).isEqualTo(901L);
        assertThat(tickets.getTicket(closed, ADMIN).assignedTo()).isEqualTo(901L);
    }

    // R10: Events

    @Test
    @DisplayName("R10.1 — publishes TicketCreatedEvent with the new ticket and its raiser")
    void givenRaviHandlesPlumbing_whenPriyaCreatesATicket_thenTicketCreatedEventIsPublished() {
        // given
        handles(RAVI, "Plumbing");

        // when
        var id = raise(PRIYA, "Leak", "Plumbing");

        // then
        assertThat(events.stream(TicketCreatedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.ticket().id()).isEqualTo(id);
            assertThat(event.ticket().assignedTo()).isEqualTo(901L);
            assertThat(event.actorId()).isEqualTo(900L);
        });
    }

    @Test
    @DisplayName("R10.1 — publishes TicketAssignedEvent with the previous assignee when the admin assigns a ticket")
    void givenRavisTicket_whenTheAdminAssignsItToAnita_thenTicketAssignedEventIsPublished() {
        // given
        var id = raiseFor(RAVI);
        signInAs(ADMIN);

        // when
        tickets.assignTicket(id, 903L);

        // then
        assertThat(events.stream(TicketAssignedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.ticket().assignedTo()).isEqualTo(903L);
            assertThat(event.previousAssigneeId()).isEqualTo(901L);
            assertThat(event.actorId()).isEqualTo(1L);
        });
    }

    @Test
    @DisplayName("R10.1 — publishes TicketAssignedEvent without an actor when a ticket is handed over")
    void givenRavisOpenTicketAndAnotherPlumber_whenRaviIsDeactivated_thenTicketAssignedEventIsPublished() {
        // given
        var id = raiseFor(RAVI);
        handles(ANITA, "Plumbing");

        // when
        deactivate(RAVI);

        // then
        assertThat(events.stream(TicketAssignedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.ticket().id()).isEqualTo(id);
            assertThat(event.ticket().assignedTo()).isEqualTo(903L);
            assertThat(event.previousAssigneeId()).isEqualTo(901L);
            assertThat(event.actorId()).isNull();
        });
    }

    @Test
    @DisplayName("R10.1 — publishes TicketStatusChangedEvent with the previous status")
    void givenRavisOpenTicket_whenHeStartsWork_thenTicketStatusChangedEventIsPublished() {
        // given
        var id = raiseFor(RAVI);

        // when
        tickets.changeStatus(id, OPEN, IN_PROGRESS, RAVI);

        // then
        assertThat(events.stream(TicketStatusChangedEvent.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.ticket().status()).isEqualTo(IN_PROGRESS);
                    assertThat(event.previousStatus()).isEqualTo(OPEN);
                    assertThat(event.actorId()).isEqualTo(901L);
                });
    }

    @Test
    @DisplayName("R10.1 — publishes TicketUpdatedEvent when the admin updates a ticket")
    void givenRavisTicket_whenTheAdminUpdatesIt_thenTicketUpdatedEventIsPublished() {
        // given
        var id = raiseFor(RAVI);
        signInAs(ADMIN);

        // when
        tickets.updateTicket(new UpdateTicketCmd(id, "Burst pipe", "Details", CRITICAL, plumbing()));

        // then
        assertThat(events.stream(TicketUpdatedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.ticket().title()).isEqualTo("Burst pipe");
            assertThat(event.ticket().priority()).isEqualTo(CRITICAL);
            assertThat(event.actorId()).isEqualTo(1L);
        });
    }

    @Test
    @DisplayName("R10.1 — publishes TicketCommentAddedEvent with the comment and its author")
    void givenRavisTicket_whenPriyaComments_thenTicketCommentAddedEventIsPublished() {
        // given
        var id = raiseFor(RAVI);

        // when
        tickets.addComment(new AddCommentCmd(id, 900L, "Any update?"), PRIYA);

        // then
        assertThat(events.stream(TicketCommentAddedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.ticket().id()).isEqualTo(id);
            assertThat(event.comment()).isEqualTo("Any update?");
            assertThat(event.actorId()).isEqualTo(900L);
        });
    }

    @Test
    @DisplayName("R10.2 — sends a committed ticket's event to the tickets exchange with its routing key")
    void givenAQueueBoundToEveryTicketEvent_whenATicketIsCreated_thenTheEventArrivesAsTicketCreated() {
        // given
        var queue = aQueueForEveryTicketEvent();

        // when
        var id = raise(PRIYA, "Leak", "Plumbing");

        // then
        var message = rabbitTemplate.receive(queue, 10_000);
        assertThat(message).isNotNull();
        assertThat(message.getMessageProperties().getReceivedRoutingKey()).isEqualTo("ticket.created");
        assertThat(rabbitTemplate.getMessageConverter().fromMessage(message))
                .isInstanceOfSatisfying(
                        TicketCreatedEvent.class,
                        event -> assertThat(event.ticket().id()).isEqualTo(id));
    }

    @Test
    @DisplayName("R10.2 — sends nothing for a change that rolls back")
    void givenAQueueBoundToEveryTicketEvent_whenATicketIsCreatedInATransactionThatRollsBack_thenNothingArrives() {
        // given
        var queue = aQueueForEveryTicketEvent();
        signInAs(PRIYA);

        // when
        tx.executeWithoutResult(status -> {
            tickets.createTicket(new CreateTicketCmd("Leak", "Details", MEDIUM, plumbing(), 900L));
            status.setRollbackOnly();
        });

        // then
        assertThat(rabbitTemplate.receive(queue, 1_000)).isNull();
        assertThat(ticketCount()).isZero();
    }

    @Test
    @DisplayName("R10.3 — publishes nothing for a rejected move, a refused one or an assignment that changes nothing")
    void givenRavisTicket_whenAStaleMoveARefusedMoveAndASameAssigneeAssignmentHappen_thenNothingIsPublished() {
        // given
        var id = raiseFor(RAVI);
        var before = events.stream(TicketEvent.class).count();

        // when
        catchThrowable(() -> tickets.changeStatus(id, IN_PROGRESS, RESOLVED, RAVI));
        catchThrowable(() -> tickets.changeStatus(id, OPEN, IN_PROGRESS, PRIYA));
        signInAs(ADMIN);
        tickets.assignTicket(id, 901L);

        // then
        assertThat(events.stream(TicketEvent.class).count()).isEqualTo(before);
    }

    @Test
    @DisplayName("R10.4 — keeps the event of a change made while RabbitMQ is down and sends it once it is back")
    void givenRabbitMqIsDown_whenPriyaRaisesATicket_thenItsEventArrivesOnceRabbitMqIsBack() throws Exception {
        // given
        var queue = aLastingQueueForEveryTicketEvent();
        rabbitMq.execInContainer("rabbitmqctl", "stop_app");

        // when
        long id;
        try {
            id = raise(PRIYA, "Leak", "Plumbing");
        } finally {
            rabbitMq.execInContainer("rabbitmqctl", "start_app");
        }

        // then
        assertThat(ticketCount()).isOne();
        assertThat(receiveEvent(queue))
                .isInstanceOfSatisfying(
                        TicketCreatedEvent.class,
                        event -> assertThat(event.ticket().id()).isEqualTo(id));
    }

    @Test
    @DisplayName("R10.4 — sends an event that a crash kept from being sent after the commit")
    void givenTheApplicationCrashedBeforeSendingAnEvent_whenItRunsAgain_thenTheEventArrives() {
        // given
        var id = raise(PRIYA, "Leak", "Plumbing");
        var unsent = events.stream(TicketCreatedEvent.class)
                .filter(created -> created.ticket().id() == id)
                .findFirst()
                .orElseThrow();
        var queue = aLastingQueueForEveryTicketEvent();

        // when the event is stored as it is between the commit and the sending
        tx.executeWithoutResult(_ -> publications.create(TargetEventPublication.of(
                unsent, PublicationTargetIdentifier.of(THE_RELAY), Instant.now().minus(1, ChronoUnit.HOURS))));

        // then
        assertThat(receiveEvent(queue))
                .isInstanceOfSatisfying(
                        TicketCreatedEvent.class,
                        event -> assertThat(event.ticket().id()).isEqualTo(id));
    }

    @Test
    @DisplayName("R10.5 — keeps nothing of a comment's event once it was sent")
    void givenPriyasTicket_whenPriyaCommentsOnIt_thenTheSentEventIsNoLongerStored() {
        // given
        var id = raise(PRIYA, "Leak", "Plumbing");
        var queue = aQueueForEveryTicketEvent();

        // when
        as(PRIYA, () -> {
            tickets.addComment(new AddCommentCmd(id, 900L, "My key is under the mat"), PRIYA);
            return null;
        });

        // then
        assertThat(receiveEvent(queue)).isInstanceOf(TicketCommentAddedEvent.class);
        assertThat(storedEventsWith("My key is under the mat")).isZero();
    }

    // The vocabulary the tests above are written in

    /** How many events the table of the events to send holds with the text. */
    Integer storedEventsWith(String text) {
        return jdbcTemplate.queryForObject(
                "select count(*) from event_publication where serialized_event like ?",
                Integer.class,
                "%" + text + "%");
    }

    /** A ticket Priya raised in Plumbing, which the staff member handles: it is assigned to them. */
    long raiseFor(SecurityUser plumber) {
        handles(plumber, "Plumbing");
        return raise(PRIYA, "Leak", "Plumbing");
    }

    long raise(SecurityUser raiser, String title, String category) {
        return raise(raiser, title, category, MEDIUM);
    }

    long raise(SecurityUser raiser, String title, String category, TicketPriority priority) {
        return as(
                raiser,
                () -> tickets.createTicket(new CreateTicketCmd(
                        title, "Details of " + title, priority, categoryId(category), raiser.getId())));
    }

    long raiseWith(SecurityUser raiser, List<ImageUpload> images) {
        return as(
                raiser,
                () -> tickets.createTicket(new CreateTicketCmd(
                        "Broken tap", "The tap is broken.", MEDIUM, plumbing(), raiser.getId(), images)));
    }

    /** The page as the user's browser shows it. */
    String render(WicketTester tester, SecurityUser user, Class<? extends Page> page, PageParameters parameters) {
        signInAs(user);
        tester.startPage(page, parameters);
        tester.assertRenderedPage(page);
        return tester.getLastResponseAsString();
    }

    /** Runs the action signed in as the user, then signs them out again. */
    <T> T as(SecurityUser user, Supplier<T> action) {
        var before = SecurityContextHolder.getContext().getAuthentication();
        signInAs(user);
        try {
            return action.get();
        } finally {
            if (before == null) {
                TestSecurityContextHolder.clearContext();
            } else {
                TestSecurityContextHolder.setAuthentication(before);
            }
        }
    }

    static void signInAs(SecurityUser user) {
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    void handles(SecurityUser staff, String... categories) {
        for (var category : categories) {
            sql(
                    "insert into staff_categories(user_id, category_id) values (?, ?)",
                    staff.getId(),
                    categoryId(category));
        }
    }

    /** Deactivates the staff member as the staff component does: the account and the event, in one transaction. */
    void deactivate(SecurityUser staff) {
        tx.executeWithoutResult(status -> {
            jdbcTemplate.update("update users set active = false where id = ?", staff.getId());
            publisher.publishEvent(new StaffDeactivatedEvent(staff.getId()));
        });
    }

    /** Puts the ticket in the status directly, as if it had been moved there. */
    void setStatus(long ticketId, TicketStatus status) {
        sql("update tickets set status = ? where id = ?", status.name(), ticketId);
    }

    void createdDaysAgo(long ticketId, int days) {
        sql("update tickets set created_at = now() - make_interval(days => ?) where id = ?", days, ticketId);
    }

    long categoryId(String name) {
        var ids = jdbcTemplate.queryForList("select id from categories where name = ?", Long.class, name);
        return ids.isEmpty() ? 999L : ids.getFirst();
    }

    long plumbing() {
        return categoryId("Plumbing");
    }

    long electrical() {
        return categoryId("Electrical");
    }

    long ticketCount() {
        return jdbcTemplate.queryForObject("select count(*) from tickets", Long.class);
    }

    static TicketFilter noFilter() {
        return new TicketFilter(null, null, null, null, false);
    }

    static TicketRange firstPage() {
        return TicketRange.first(20);
    }

    static TicketRange sortedBy(String property) {
        return new TicketRange(0, 20, property, true);
    }

    static List<String> titles(List<TicketSummary> listed) {
        return listed.stream().map(TicketSummary::title).toList();
    }

    /** A queue of its own that receives every ticket event, removed when the test's connection closes. */
    String aQueueForEveryTicketEvent() {
        var queue = amqpAdmin.declareQueue();
        amqpAdmin.declareBinding(new Binding(
                queue.getName(),
                Binding.DestinationType.QUEUE,
                TicketMessagingConfig.EXCHANGE,
                TicketMessagingConfig.ALL_EVENTS,
                null));
        return queue.getName();
    }

    /** A queue like {@link #aQueueForEveryTicketEvent}, which outlives the broker's restart; removed after the test. */
    String aLastingQueueForEveryTicketEvent() {
        amqpAdmin.declareQueue(new Queue(LASTING_QUEUE, true));
        amqpAdmin.declareBinding(new Binding(
                LASTING_QUEUE,
                Binding.DestinationType.QUEUE,
                TicketMessagingConfig.EXCHANGE,
                TicketMessagingConfig.ALL_EVENTS,
                null));
        return LASTING_QUEUE;
    }

    /** The next event to arrive in the queue within 15 seconds, if any. */
    @Nullable
    Object receiveEvent(String queue) {
        return rabbitTemplate.receiveAndConvert(queue, 15_000);
    }

    static ConstraintViolationException catchRejection(Runnable action) {
        var thrown = catchThrowable(action);
        assertThat(thrown).isInstanceOf(ConstraintViolationException.class);
        return (ConstraintViolationException) thrown;
    }

    static @Nullable Throwable catchThrowable(Runnable action) {
        try {
            action.run();
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    /** The names of the values the rejection is about, such as {@code title}. */
    static List<String> rejectedValues(ConstraintViolationException rejection) {
        var values = new ArrayList<String>();
        for (ConstraintViolation<?> violation : rejection.getConstraintViolations()) {
            String name = "";
            for (var node : violation.getPropertyPath()) {
                name = node.getName();
            }
            values.add(name);
        }
        return values.stream().distinct().toList();
    }

    void sql(String statement, Object... args) {
        tx.executeWithoutResult(status -> jdbcTemplate.update(statement, args));
    }
}
