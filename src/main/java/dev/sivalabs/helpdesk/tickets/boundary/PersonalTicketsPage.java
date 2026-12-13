package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwLinkFilter;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.tickets.control.TicketScope;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import dev.sivalabs.helpdesk.users.AuthUtils;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;

/**
 * A list of the signed-in user's own tickets, by status ({@code ?status=OPEN}): those a resident raised
 * ({@link MyTicketsPage}) or those assigned to a staff member ({@link AssignedTicketsPage}).
 */
abstract class PersonalTicketsPage extends HelpDeskPage {

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private AccessPolicy accessPolicy;

    private final TicketScope scope;

    private IModel<Map<TicketStatus, Long>> counts;

    protected PersonalTicketsPage(PageParameters parameters, TicketScope scope) {
        super(parameters);
        this.scope = scope;
    }

    /** Whether the user has this list at all. */
    protected abstract boolean mayOpen(AccessPolicy accessPolicy, @Nullable Object principal);

    /** What the page shows while the user has no tickets, with the id {@code noTickets}. */
    protected abstract SwEmptyState noTickets();

    /** "New Ticket" for those who may raise one, with the id {@code newTicket}. */
    protected abstract Component newTicket();

    /** The column the list shows besides the usual ones: who raised a ticket, or who it is assigned to. */
    protected abstract TicketTable.Column column();

    @Override
    protected void onInitialize() {
        super.onInitialize();
        if (!mayOpen(accessPolicy, principal())) {
            throw new AccessDeniedException("This list is not for " + principal());
        }
        counts = LoadableDetachableModel.of(
                () -> ticketService.countByStatus(scope, AuthUtils.getCurrentUserIdOrThrow()));
        add(empty(), toolbar(status(), newTicket()), tickets());
    }

    private Component empty() {
        return noTickets().setIcon("ticket").setHeadingLevel(2).setBorder(true).add(new VisibleWhen(hasNoTickets()));
    }

    private Component toolbar(Component... tools) {
        return new WebMarkupContainer("toolbar").add(tools).add(new VisibleWhen(hasTickets()));
    }

    /** "All" and one chip per status, each with the number of the user's tickets in it. */
    private Component status() {
        return new SwLinkFilter<TicketStatus>("status", Model.ofList(List.of(TicketStatus.values())), "status")
                .setChoiceRenderer(new LambdaChoiceRenderer<>(TicketStatus::getLabel, TicketStatus::name))
                .setNullValid(true)
                .setCount(
                        status -> status == null ? total() : counts.getObject().get(status))
                .setResetParameters("page")
                .setLabel("Filter by status");
    }

    private Component tickets() {
        var status = chosenStatus();
        return new TicketTable(
                        "tickets",
                        getPageParameters(),
                        pageable ->
                                ticketService.findTickets(scope, AuthUtils.getCurrentUserIdOrThrow(), status, pageable),
                        "No tickets with this status.",
                        column())
                .add(new VisibleWhen(hasTickets()));
    }

    /** The status in the address; an unknown one shows every ticket. */
    private @Nullable TicketStatus chosenStatus() {
        var status = getPageParameters().get("status").toOptionalString();
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return TicketStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private long total() {
        return counts.getObject().values().stream().mapToLong(Long::longValue).sum();
    }

    private IModel<Boolean> hasTickets() {
        return () -> total() > 0;
    }

    private IModel<Boolean> hasNoTickets() {
        return () -> total() == 0;
    }

    @Override
    protected void onDetach() {
        // the counts are read by the filter's chips and the visibility checks, which hold no model of their own; a
        // refused user never gets them, since onInitialize throws first
        if (counts != null) {
            counts.detach();
        }
        super.onDetach();
    }
}
