package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import org.apache.wicket.Page;
import org.jspecify.annotations.Nullable;

/** The ticket list of the user's role: their own tickets (USER), those assigned to them (STAFF), or every ticket. */
enum TicketList {
    MINE("My Tickets", "/tickets/mine", MyTicketsPage.class),
    ASSIGNED("Assigned to Me", "/tickets/assigned", AssignedTicketsPage.class),
    ALL("All Tickets", "/tickets", AllTicketsPage.class);

    private final String title;
    private final String path;
    private final Class<? extends Page> page;

    TicketList(String title, String path, Class<? extends Page> page) {
        this.title = title;
        this.path = path;
        this.page = page;
    }

    static TicketList of(AccessPolicy accessPolicy, @Nullable Object principal) {
        if (accessPolicy.canViewOwnTickets(principal)) return MINE;
        if (accessPolicy.canViewAssignedTickets(principal)) return ASSIGNED;
        return ALL;
    }

    String path() {
        return path;
    }

    Class<? extends Page> page() {
        return page;
    }

    Crumb crumb() {
        return new Crumb(title, path);
    }
}
