package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwEmptyState;
import dev.sivalabs.helpdesk.tickets.control.TicketScope;
import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import org.apache.wicket.Component;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.jspecify.annotations.Nullable;

/** `list-my-tickets`, for residents: the tickets they raised. */
public class MyTicketsPage extends PersonalTicketsPage {

    public MyTicketsPage(PageParameters parameters) {
        super(parameters, TicketScope.RAISED_BY);
    }

    @Override
    protected String title() {
        return "My Tickets";
    }

    @Override
    protected String navigationPath() {
        return "/tickets/mine";
    }

    @Override
    protected boolean mayOpen(AccessPolicy accessPolicy, @Nullable Object principal) {
        return accessPolicy.canViewOwnTickets(principal);
    }

    @Override
    protected SwEmptyState noTickets() {
        return new SwEmptyState("noTickets", "No tickets yet", "Report an issue and follow its progress here.")
                .setContent(new NewTicketButton(SwEmptyState.CONTENT_ID));
    }

    @Override
    protected Component newTicket() {
        return new NewTicketButton("newTicket");
    }

    @Override
    protected TicketTable.Column column() {
        return TicketTable.Column.ASSIGNED_TO;
    }
}
