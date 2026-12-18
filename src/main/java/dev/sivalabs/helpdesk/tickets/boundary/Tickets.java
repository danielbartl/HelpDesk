package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.tickets.control.AddCommentCmd;
import dev.sivalabs.helpdesk.tickets.control.CreateTicketCmd;
import dev.sivalabs.helpdesk.tickets.control.TicketDesk;
import dev.sivalabs.helpdesk.tickets.control.TicketFilter;
import dev.sivalabs.helpdesk.tickets.control.TicketScope;
import dev.sivalabs.helpdesk.tickets.control.UpdateTicketCmd;
import dev.sivalabs.helpdesk.tickets.entity.AttachmentContent;
import dev.sivalabs.helpdesk.tickets.entity.AttachmentView;
import dev.sivalabs.helpdesk.tickets.entity.CommentView;
import dev.sivalabs.helpdesk.tickets.entity.FoundTickets;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import dev.sivalabs.helpdesk.tickets.entity.TicketRange;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The ticket pages' entry point: each use case in its own transaction, with the access rules of AccessPolicy. */
@Component
public class Tickets {
    private final TicketDesk ticketDesk;

    Tickets(TicketDesk ticketDesk) {
        this.ticketDesk = ticketDesk;
    }

    /**
     * Creates an OPEN ticket in an active category and assigns it automatically (see {@link #chooseAssignee}).
     *
     * @return the id of the new ticket
     */
    @Transactional
    @PreAuthorize("@accessPolicy.canCreateTicket(principal)")
    public Long createTicket(CreateTicketCmd cmd) {
        return ticketDesk.createTicket(cmd);
    }

    /**
     * A page of the tickets the user raised or is assigned, optionally only those in one status. Sorts by the
     * columns the list offers ({@link #SORTABLE}), newest first otherwise, with the id last for a stable order
     * across pages.
     */
    @Transactional(readOnly = true)
    public FoundTickets findTickets(TicketScope scope, Long userId, @Nullable TicketStatus status, TicketRange range) {
        return ticketDesk.findTickets(scope, userId, status, range);
    }

    /** A page of every ticket matching the filter, sorted as {@link #findTickets}. */
    @Transactional(readOnly = true)
    @PreAuthorize("@accessPolicy.canViewAllTickets(principal)")
    public FoundTickets findAllTickets(TicketFilter filter, TicketRange range) {
        return ticketDesk.findAllTickets(filter, range);
    }

    /**
     * The ticket, if the principal may view it ({@code AccessPolicy#canViewTicket}). A ticket the principal
     * may not view is reported as not found, so its existence does not leak.
     */
    @Transactional(readOnly = true)
    public TicketDetails getTicket(Long id, Object principal) {
        return ticketDesk.getTicket(id, principal);
    }

    /**
     * Moves the ticket from {@code expected} to {@code target} along the workflow
     * ({@link TicketStatus#nextStatuses}). ADMIN may move any ticket, STAFF only those assigned to them; others get
     * not-found, as on the details page. Fails when the ticket is no longer in {@code expected} (someone else
     * changed it meanwhile) or the move is not allowed. Records when the ticket was resolved and closed; reopening
     * clears the resolution time.
     */
    @Transactional
    public void changeStatus(Long id, TicketStatus expected, TicketStatus target, Object principal) {
        ticketDesk.changeStatus(id, expected, target, principal);
    }

    /**
     * Assigns the ticket to an active staff member, whether or not they handle its category. A CLOSED
     * ticket keeps its assignee.
     *
     * @return {@code false} when the ticket was already assigned to that staff member
     */
    @Transactional
    @PreAuthorize("@accessPolicy.canAssignTicket(principal)")
    public boolean assignTicket(Long id, Long staffId) {
        return ticketDesk.assignTicket(id, staffId);
    }

    /**
     * Updates the ticket's title, description, priority and category. The category must be active, or
     * the one the ticket already has (so a ticket in a deactivated category can still be edited). Changing the
     * category does not reassign the ticket.
     */
    @Transactional
    @PreAuthorize("@accessPolicy.canUpdateTicketDetails(principal)")
    public void updateTicket(UpdateTicketCmd cmd) {
        ticketDesk.updateTicket(cmd);
    }

    /** The ticket's image attachments without their bytes, if the principal may view the ticket. */
    @Transactional(readOnly = true)
    public List<AttachmentView> findAttachments(Long ticketId, Object principal) {
        return ticketDesk.findAttachments(ticketId, principal);
    }

    /** One attachment's bytes; not found unless the principal may view its ticket. */
    @Transactional(readOnly = true)
    public AttachmentContent getAttachment(Long ticketId, Long attachmentId, Object principal) {
        return ticketDesk.getAttachment(ticketId, attachmentId, principal);
    }

    /** The ticket's comments, oldest first, if the principal may view the ticket. */
    @Transactional(readOnly = true)
    public List<CommentView> findComments(Long ticketId, Object principal) {
        return ticketDesk.findComments(ticketId, principal);
    }

    /**
     * Adds a comment by {@code authorId}. ADMIN may comment on any ticket, STAFF on tickets assigned to
     * them and USER on tickets they raised ({@code AccessPolicy#canComment}); others get not-found, as on the
     * details page. A CLOSED ticket takes no more comments.
     */
    @Transactional
    public void addComment(AddCommentCmd cmd, Object principal) {
        ticketDesk.addComment(cmd, principal);
    }

    /** Whether any ticket exists at all. */
    @Transactional(readOnly = true)
    public boolean hasAnyTickets() {
        return ticketDesk.hasAnyTickets();
    }

    /** Number of tickets per status in the user's list, every status present (zero when none). */
    @Transactional(readOnly = true)
    public Map<TicketStatus, Long> countByStatus(TicketScope scope, Long userId) {
        return ticketDesk.countByStatus(scope, userId);
    }
}
