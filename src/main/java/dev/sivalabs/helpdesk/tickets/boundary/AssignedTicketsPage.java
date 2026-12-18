package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwEmptyState;
import dev.sivalabs.helpdesk.tickets.control.TicketScope;
import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.jspecify.annotations.Nullable;

/** `list-assigned-tickets`, for staff: the tickets assigned to them. */
public class AssignedTicketsPage extends PersonalTicketsPage {

    public AssignedTicketsPage(PageParameters parameters) {
        super(parameters, TicketScope.ASSIGNED_TO);
    }

    @Override
    protected String title() {
        return "Assigned to Me";
    }

    @Override
    protected String navigationPath() {
        return "/tickets/assigned";
    }

    @Override
    protected boolean mayOpen(AccessPolicy accessPolicy, @Nullable Object principal) {
        return accessPolicy.canViewAssignedTickets(principal);
    }

    @Override
    protected SwEmptyState noTickets() {
        return new SwEmptyState(
                "noTickets", "No tickets assigned to you", "New tickets in your categories will show up here.");
    }

    /** Staff don't raise tickets. */
    @Override
    protected Component newTicket() {
        return new WebMarkupContainer("newTicket").setVisible(false);
    }

    @Override
    protected TicketTable.Column column() {
        return TicketTable.Column.RAISED_BY;
    }
}
