package dev.sivalabs.helpdesk.users;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import java.util.function.BiPredicate;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Who may do what, R6 of the users component (see its {@code package-info.java}).
 *
 * <p>Every test is about one ticket: Priya, a resident, raised it, and Ravi, a staff member, is assigned to it. Arjun
 * is another resident and Anita another staff member.
 */
class AccessPolicyTests {
    final AccessPolicy policy = new AccessPolicy();

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"ADMINISTRATOR, true", "PRIYA_RESIDENT, true", "RAVI_STAFF, false"})
    @DisplayName("R6.1 — lets an administrator and a resident create tickets, but not a staff member")
    void givenAUser_whenAskingWhetherTheyMayCreateATicket_thenTheirRoleDecides(Person person, boolean expected) {
        // given
        var principal = person.principal();

        // when
        var allowed = policy.canCreateTicket(principal);

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"ADMINISTRATOR, false", "PRIYA_RESIDENT, true", "RAVI_STAFF, false"})
    @DisplayName("R6.2 — lets only a resident open the list of their own tickets")
    void givenAUser_whenAskingWhetherTheyMayListTheirOwnTickets_thenOnlyAResidentMay(Person person, boolean expected) {
        // given
        var principal = person.principal();

        // when
        var allowed = policy.canViewOwnTickets(principal);

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"ADMINISTRATOR, false", "PRIYA_RESIDENT, false", "RAVI_STAFF, true"})
    @DisplayName("R6.3 — lets only a staff member open the list of the tickets assigned to them")
    void givenAUser_whenAskingWhetherTheyMayListAssignedTickets_thenOnlyAStaffMemberMay(
            Person person, boolean expected) {
        // given
        var principal = person.principal();

        // when
        var allowed = policy.canViewAssignedTickets(principal);

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "ADMINISTRATOR, true",
        "PRIYA_RESIDENT, true",
        "ARJUN_RESIDENT, false",
        "RAVI_STAFF, true",
        "ANITA_STAFF, false"
    })
    @DisplayName("R6.4 — lets an administrator, the assignee and the resident who raised a ticket see it")
    void givenATicket_whenAskingWhetherAUserMaySeeIt_thenOnlyThoseConcernedMay(Person person, boolean expected) {
        // given
        var ticket = raisedByPriyaAndAssignedToRavi();

        // when
        var allowed = policy.canViewTicket(person.principal(), ticket.raisedBy(), ticket.assignedTo());

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "ADMINISTRATOR, true",
        "PRIYA_RESIDENT, true",
        "ARJUN_RESIDENT, false",
        "RAVI_STAFF, true",
        "ANITA_STAFF, false"
    })
    @DisplayName("R6.4 — lets an administrator, the assignee and the resident who raised a ticket comment on it")
    void givenATicket_whenAskingWhetherAUserMayComment_thenOnlyThoseConcernedMay(Person person, boolean expected) {
        // given
        var ticket = raisedByPriyaAndAssignedToRavi();

        // when
        var allowed = policy.canComment(person.principal(), ticket.raisedBy(), ticket.assignedTo());

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"ADMINISTRATOR, true", "PRIYA_RESIDENT, false", "RAVI_STAFF, false"})
    @DisplayName("R6.4 — lets no staff member see a ticket that is assigned to nobody")
    void givenAnUnassignedTicketOfArjun_whenAskingWhetherAUserMaySeeIt_thenOnlyTheAdministratorMay(
            Person person, boolean expected) {
        // given
        var ticket = new Ticket(Person.ARJUN_RESIDENT.id, null);

        // when
        var allowed = policy.canViewTicket(person.principal(), ticket.raisedBy(), ticket.assignedTo());

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "ADMINISTRATOR, true",
        "PRIYA_RESIDENT, false",
        "ARJUN_RESIDENT, false",
        "RAVI_STAFF, true",
        "ANITA_STAFF, false"
    })
    @DisplayName("R6.5 — lets an administrator and the assignee change a ticket's status")
    void givenATicket_whenAskingWhetherAUserMayChangeItsStatus_thenOnlyTheAdministratorAndTheAssigneeMay(
            Person person, boolean expected) {
        // given
        var ticket = raisedByPriyaAndAssignedToRavi();

        // when
        var allowed = policy.canUpdateTicketStatus(person.principal(), ticket.assignedTo());

        // then
        assertThat(allowed).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(OnATicket.class)
    @DisplayName("R6.6 — allows a staff member nothing on a ticket they raised but aren't assigned to")
    void givenATicketRaisedByAStaffMember_whenAskingWhatTheyMayDoWithIt_thenTheyMayNot(OnATicket permission) {
        // given
        var ticket = new Ticket(Person.RAVI_STAFF.id, null);

        // when
        var allowed = permission.isGiven(policy, Person.RAVI_STAFF, ticket);

        // then
        assertThat(allowed).isFalse();
    }

    @ParameterizedTest
    @EnumSource(OnATicket.class)
    @DisplayName("R6.6 — allows a resident nothing on a ticket they are assigned to but didn't raise")
    void givenATicketAssignedToAResident_whenAskingWhatTheyMayDoWithIt_thenTheyMayNot(OnATicket permission) {
        // given
        var ticket = new Ticket(Person.ARJUN_RESIDENT.id, Person.PRIYA_RESIDENT.id);

        // when
        var allowed = permission.isGiven(policy, Person.PRIYA_RESIDENT, ticket);

        // then
        assertThat(allowed).isFalse();
    }

    @ParameterizedTest
    @EnumSource(ForAdministrators.class)
    @DisplayName("R6.7 — lets an administrator do what is for administrators")
    void givenTheAdministrator_whenAskingForAnAdministratorsPermission_thenTheyHaveIt(ForAdministrators permission) {
        // given
        var principal = Person.ADMINISTRATOR.principal();

        // when
        var allowed = permission.isGiven(policy, principal);

        // then
        assertThat(allowed).isTrue();
    }

    @ParameterizedTest
    @EnumSource(ForAdministrators.class)
    @DisplayName("R6.7 — doesn't let a staff member do what is for administrators")
    void givenAStaffMember_whenAskingForAnAdministratorsPermission_thenTheyDoNotHaveIt(ForAdministrators permission) {
        // given
        var principal = Person.RAVI_STAFF.principal();

        // when
        var allowed = permission.isGiven(policy, principal);

        // then
        assertThat(allowed).isFalse();
    }

    @ParameterizedTest
    @EnumSource(ForAdministrators.class)
    @DisplayName("R6.7 — doesn't let a resident do what is for administrators")
    void givenAResident_whenAskingForAnAdministratorsPermission_thenTheyDoNotHaveIt(ForAdministrators permission) {
        // given
        var principal = Person.PRIYA_RESIDENT.principal();

        // when
        var allowed = permission.isGiven(policy, principal);

        // then
        assertThat(allowed).isFalse();
    }

    @ParameterizedTest
    @EnumSource(OfAnyKind.class)
    @DisplayName("R6.8 — allows nothing when nobody is signed in")
    void givenNobodyIsSignedIn_whenAskingForAPermission_thenItIsNotGiven(OfAnyKind permission) {
        // given
        Object nobody = null;

        // when
        var allowed = permission.isGiven(policy, nobody);

        // then
        assertThat(allowed).isFalse();
    }

    @ParameterizedTest
    @EnumSource(OfAnyKind.class)
    @DisplayName("R6.8 — allows a visitor nothing")
    void givenAVisitor_whenAskingForAPermission_thenItIsNotGiven(OfAnyKind permission) {
        // given
        var visitor = "anonymousUser"; // what Spring Security calls someone who is not signed in

        // when
        var allowed = permission.isGiven(policy, visitor);

        // then
        assertThat(allowed).isFalse();
    }

    // The vocabulary the tests above are written in

    enum Person {
        ADMINISTRATOR(1L, Role.ROLE_ADMIN),
        RAVI_STAFF(2L, Role.ROLE_STAFF),
        ANITA_STAFF(3L, Role.ROLE_STAFF),
        PRIYA_RESIDENT(4L, Role.ROLE_USER),
        ARJUN_RESIDENT(5L, Role.ROLE_USER);

        final Long id;
        final Role role;

        Person(Long id, Role role) {
            this.id = id;
            this.role = role;
        }

        SecurityUser principal() {
            return new SecurityUser(id, name(), name().toLowerCase() + "@example.com", "secret", role);
        }
    }

    record Ticket(Long raisedBy, @Nullable Long assignedTo) {}

    static Ticket raisedByPriyaAndAssignedToRavi() {
        return new Ticket(Person.PRIYA_RESIDENT.id, Person.RAVI_STAFF.id);
    }

    enum OnATicket {
        SEE,
        COMMENT,
        CHANGE_STATUS;

        boolean isGiven(AccessPolicy policy, Person person, Ticket ticket) {
            var principal = person.principal();
            return switch (this) {
                case SEE -> policy.canViewTicket(principal, ticket.raisedBy(), ticket.assignedTo());
                case COMMENT -> policy.canComment(principal, ticket.raisedBy(), ticket.assignedTo());
                case CHANGE_STATUS -> policy.canUpdateTicketStatus(principal, ticket.assignedTo());
            };
        }
    }

    enum ForAdministrators {
        LIST_ALL_TICKETS(AccessPolicy::canViewAllTickets),
        ASSIGN_A_TICKET(AccessPolicy::canAssignTicket),
        CHANGE_A_TICKETS_DETAILS(AccessPolicy::canUpdateTicketDetails),
        MANAGE_RESIDENTS_AND_STAFF(AccessPolicy::canManageUsers),
        MANAGE_CATEGORIES(AccessPolicy::canManageCategories),
        VIEW_ANALYTICS(AccessPolicy::canViewAnalytics);

        private final BiPredicate<AccessPolicy, @Nullable Object> check;

        ForAdministrators(BiPredicate<AccessPolicy, @Nullable Object> check) {
            this.check = check;
        }

        boolean isGiven(AccessPolicy policy, @Nullable Object principal) {
            return check.test(policy, principal);
        }
    }

    enum OfAnyKind {
        CREATE_A_TICKET(AccessPolicy::canCreateTicket),
        LIST_OWN_TICKETS(AccessPolicy::canViewOwnTickets),
        LIST_ASSIGNED_TICKETS(AccessPolicy::canViewAssignedTickets),
        LIST_ALL_TICKETS(AccessPolicy::canViewAllTickets),
        SEE_A_TICKET(
                (policy, principal) -> policy.canViewTicket(principal, Person.PRIYA_RESIDENT.id, Person.RAVI_STAFF.id)),
        COMMENT_ON_A_TICKET(
                (policy, principal) -> policy.canComment(principal, Person.PRIYA_RESIDENT.id, Person.RAVI_STAFF.id)),
        CHANGE_A_TICKETS_STATUS((policy, principal) -> policy.canUpdateTicketStatus(principal, Person.RAVI_STAFF.id)),
        ASSIGN_A_TICKET(AccessPolicy::canAssignTicket),
        CHANGE_A_TICKETS_DETAILS(AccessPolicy::canUpdateTicketDetails),
        MANAGE_RESIDENTS_AND_STAFF(AccessPolicy::canManageUsers),
        MANAGE_CATEGORIES(AccessPolicy::canManageCategories),
        VIEW_ANALYTICS(AccessPolicy::canViewAnalytics);

        private final BiPredicate<AccessPolicy, @Nullable Object> check;

        OfAnyKind(BiPredicate<AccessPolicy, @Nullable Object> check) {
            this.check = check;
        }

        boolean isGiven(AccessPolicy policy, @Nullable Object principal) {
            return check.test(policy, principal);
        }
    }
}
