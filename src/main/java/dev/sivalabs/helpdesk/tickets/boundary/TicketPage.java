package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/**
 * `view-ticket`, for those who may view the ticket, with what each may do to it: move it along its workflow, comment
 * on it, and, for ADMIN, edit and assign it. Every action comes back here, to the ticket as it is now.
 */
public class TicketPage extends HelpDeskPage {

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private AccessPolicy accessPolicy;

    private IModel<TicketDetails> ticket;

    public TicketPage(PageParameters parameters) {
        super(parameters);
    }

    /** The parameters that open the ticket with the id. */
    public static PageParameters parametersFor(long ticketId) {
        return new PageParameters().set("id", ticketId);
    }

    @Override
    protected String title() {
        return "Ticket #" + idParameter();
    }

    @Override
    protected String navigationPath() {
        return TicketList.of(accessPolicy, principal()).path();
    }

    @Override
    protected List<Crumb> breadcrumb() {
        return List.of(Crumb.HOME, TicketList.of(accessPolicy, principal()).crumb());
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        ticket = ticket();
        add(details(), comments(), assignment());
    }

    /** Loaded now, so that a ticket the user may not view is not found before anything renders. */
    private IModel<TicketDetails> ticket() {
        return new LoadableDetachableModel<>(ticketService.getTicket(idParameter(), principal())) {
            @Override
            protected TicketDetails load() {
                return ticketService.getTicket(idParameter(), principal());
            }
        };
    }

    private Component details() {
        return new TicketDetailsPanel("details", ticket);
    }

    private Component comments() {
        return new TicketCommentsPanel("comments", ticket);
    }

    /** For ADMIN, until the ticket is closed. */
    private Component assignment() {
        return new TicketAssignmentPanel("assignment", ticket)
                .setVisible(accessPolicy.canAssignTicket(principal())
                        && ticket.getObject().status() != TicketStatus.CLOSED);
    }
}
