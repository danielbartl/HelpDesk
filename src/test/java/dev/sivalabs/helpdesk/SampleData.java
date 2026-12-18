package dev.sivalabs.helpdesk;

import dev.jbaby.fullstack4j.springboot.test.sample.SampleClock;
import dev.jbaby.fullstack4j.springboot.test.sample.SignedInAs;
import dev.jbaby.fullstack4j.springboot.test.sketch.Personas;
import dev.jbaby.fullstack4j.springboot.test.sketch.SketchToolbar;
import dev.sivalabs.helpdesk.categories.boundary.Categories;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.residents.boundary.Residents;
import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.staff.boundary.Staff;
import dev.sivalabs.helpdesk.staff.control.CreateStaffCmd;
import dev.sivalabs.helpdesk.staff.control.UpdateStaffCmd;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import dev.sivalabs.helpdesk.tickets.boundary.Tickets;
import dev.sivalabs.helpdesk.tickets.control.AddCommentCmd;
import dev.sivalabs.helpdesk.tickets.control.CreateTicketCmd;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.datafaker.Faker;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;

/**
 * The help desk as people would find it after a month: staff members with their kinds of work, residents, and
 * tickets in every status, with comments. Everything is created through the facades, signed in as the person who may
 * do it, so their rules apply to the sample data too. For {@code ./mvnw spring-boot:test-run} and the screenshot tour;
 * it only ever fills the throwaway database of {@link TestcontainersConfig}. With
 * {@code --fullstack4j.sample-data=empty}, only the administrator from the first migration is there.
 */
@TestConfiguration(proxyBeanMethods = false)
public class SampleData {
    static final String ADMIN = "admin@gmail.com";
    static final String PASSWORD = "sample-secret";

    /** The time the sample tickets were reported and worked on: the last month, then the real time again. */
    @Bean
    @Primary
    SampleClock sampleClock() {
        return new SampleClock();
    }

    @Bean
    Personas personas() {
        return new Personas().add("Administrator", ADMIN);
    }

    @Bean
    @ConditionalOnProperty(name = SketchToolbar.SAMPLE_DATA, havingValue = "full", matchIfMissing = true)
    ApplicationRunner placeSampleData(
            Faker faker,
            Personas personas,
            SampleClock clock,
            UserDetailsService users,
            Categories categories,
            Staff staff,
            Residents residents,
            Tickets tickets) {
        return args -> {
            var signedIn = new SignedInAs(users);
            clock.startAt(clock.instant().minus(Duration.ofDays(30)));

            // the people, as the administrator adds them
            var kinds = signedIn.call(ADMIN, categories::findAllCategories).stream()
                    .filter(Category::active)
                    .toList();
            var staffMembers = signedIn.call(ADMIN, () -> addStaff(faker, staff, kinds));
            var residentList = signedIn.call(ADMIN, () -> addResidents(faker, residents));
            var staffById = staffMembers.stream().collect(Collectors.toMap(StaffMember::id, Function.identity()));

            // the tickets, each reported by a resident and worked on by the staff member it went to
            for (int i = 0; i < 24; i++) {
                var resident = residentList.get(i % residentList.size());
                var kind = kinds.get(faker.random().nextInt(kinds.size()));
                var id = signedIn.call(
                        resident.email(),
                        () -> tickets.createTicket(new CreateTicketCmd(
                                faker.resolve("tickets.problems." + key(kind)),
                                "In " + faker.resolve("tickets.place") + ". " + faker.resolve("tickets.detail"),
                                pick(faker, TicketPriority.values()),
                                kind.id(),
                                resident.id())));
                clock.advance(Duration.ofHours(faker.number().numberBetween(2, 20)));
                var assignee = signedIn.call(
                        ADMIN, () -> tickets.getTicket(id, principal()).assignedTo());
                if (assignee == null || i % 4 == 0) {
                    continue; // still open
                }
                var worker = staffById.get(assignee);
                if (personas.all().size() == 1) {
                    // the people of the first ticket worked on, so both may open it
                    personas.add("Resident", resident.email()).add("Staff member", worker.email());
                }
                signedIn.run(worker.email(), () -> {
                    tickets.changeStatus(id, TicketStatus.OPEN, TicketStatus.IN_PROGRESS, principal());
                    tickets.addComment(new AddCommentCmd(id, worker.id(), faker.resolve("tickets.reply")), principal());
                });
                clock.advance(Duration.ofHours(faker.number().numberBetween(4, 48)));
                if (i % 4 == 1) {
                    continue; // in progress
                }
                signedIn.run(
                        worker.email(),
                        () -> tickets.changeStatus(id, TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, principal()));
                if (i % 4 == 3) {
                    clock.advance(Duration.ofHours(faker.number().numberBetween(12, 72)));
                    signedIn.run(
                            ADMIN,
                            () -> tickets.changeStatus(id, TicketStatus.RESOLVED, TicketStatus.CLOSED, principal()));
                }
            }
            clock.live();
        };
    }

    // four staff members, each handling two kinds of work, so every kind has someone
    private static List<StaffMember> addStaff(Faker faker, Staff staff, List<Category> kinds) {
        for (int i = 0; i < 4; i++) {
            var first = faker.name().firstName();
            var last = faker.name().lastName();
            staff.createStaffMember(
                    new CreateStaffCmd(first + " " + last, email(first, last, i), PASSWORD, mobile(faker), null));
        }
        var members = staff.findStaffMembers();
        for (int i = 0; i < members.size(); i++) {
            var member = members.get(i);
            var handled = Set.of(
                    kinds.get((2 * i) % kinds.size()).id(),
                    kinds.get((2 * i + 1) % kinds.size()).id());
            staff.updateStaffMember(
                    new UpdateStaffCmd(member.id(), member.name(), member.email(), member.mobile(), null, handled));
        }
        return staff.findStaffMembers();
    }

    private static List<Resident> addResidents(Faker faker, Residents residents) {
        for (int i = 0; i < 8; i++) {
            var first = faker.name().firstName();
            var last = faker.name().lastName();
            var flat = "%s-%d%02d"
                    .formatted(
                            pick(faker, "A", "B", "C"),
                            faker.number().numberBetween(1, 9),
                            faker.number().numberBetween(1, 12));
            residents.createResident(new CreateResidentCmd(
                    first + " " + last, email(first, last, i), PASSWORD, flat, mobile(faker), null));
        }
        return new ArrayList<>(residents.findResidents());
    }

    private static String email(String first, String last, int i) {
        return (first + "." + last).toLowerCase(Locale.ROOT).replaceAll("[^a-z.]", "") + i + "@helpdesk.example";
    }

    private static String mobile(Faker faker) {
        return "+9198" + faker.number().digits(8);
    }

    // a category's key in faker/tickets.yml: "Lift Maintenance" is lift_maintenance
    private static String key(Category category) {
        return category.name().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    @SafeVarargs
    private static <T> T pick(Faker faker, T... values) {
        return values[faker.random().nextInt(values.length)];
    }

    private static Object principal() {
        return SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
