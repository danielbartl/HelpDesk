package dev.sivalabs.helpdesk.tickets.control;

import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.staff.control.StaffDirectory;
import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.tickets.entity.AttachmentContent;
import dev.sivalabs.helpdesk.tickets.entity.AttachmentView;
import dev.sivalabs.helpdesk.tickets.entity.CommentEntity;
import dev.sivalabs.helpdesk.tickets.entity.CommentRepository;
import dev.sivalabs.helpdesk.tickets.entity.CommentView;
import dev.sivalabs.helpdesk.tickets.entity.FoundTickets;
import dev.sivalabs.helpdesk.tickets.entity.TicketAssignedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketAttachmentEntity;
import dev.sivalabs.helpdesk.tickets.entity.TicketAttachmentRepository;
import dev.sivalabs.helpdesk.tickets.entity.TicketCommentAddedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCreatedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import dev.sivalabs.helpdesk.tickets.entity.TicketEntity;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.tickets.entity.TicketRange;
import dev.sivalabs.helpdesk.tickets.entity.TicketRepository;
import dev.sivalabs.helpdesk.tickets.entity.TicketSnapshot;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatusChangedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketSummary;
import dev.sivalabs.helpdesk.tickets.entity.TicketUpdatedEvent;
import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import dev.sivalabs.helpdesk.users.control.AuthUtils;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The tickets: raising, assigning and moving them through their statuses, with the comments and attachments,
 * without transactions or authorization, which the caller's boundary brings. A command that breaks its rules is
 * rejected with a jakarta.validation.ConstraintViolationException.
 */
@Component
@Validated
public class TicketDesk {
    private static final Logger LOG = LoggerFactory.getLogger(TicketDesk.class);

    /** Tickets that still need work count towards a staff member's workload. */
    private static final EnumSet<TicketStatus> ACTIVE_STATUSES =
            EnumSet.of(TicketStatus.OPEN, TicketStatus.IN_PROGRESS);

    /** The properties a ticket list can be sorted by (its sortable column headers). */
    public static final Set<String> SORTABLE = Set.of("id", "title", "createdAt", "updatedAt");

    public static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("createdAt"));

    private final TicketRepository ticketRepository;
    private final CategoryCatalog categoryCatalog;
    private final UserAccounts userAccounts;
    private final StaffDirectory staffDirectory;
    private final AccessPolicy accessPolicy;
    private final CommentRepository commentRepository;
    private final ApplicationEventPublisher ticketEvents;
    private final TicketAttachmentRepository attachmentRepository;
    private final Clock clock;

    TicketDesk(
            TicketRepository ticketRepository,
            CategoryCatalog categoryCatalog,
            UserAccounts userAccounts,
            StaffDirectory staffDirectory,
            AccessPolicy accessPolicy,
            CommentRepository commentRepository,
            ApplicationEventPublisher ticketEvents,
            TicketAttachmentRepository attachmentRepository,
            Clock clock) {
        this.clock = clock;
        this.ticketEvents = ticketEvents;
        this.attachmentRepository = attachmentRepository;
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.categoryCatalog = categoryCatalog;
        this.userAccounts = userAccounts;
        this.staffDirectory = staffDirectory;
        this.accessPolicy = accessPolicy;
    }

    /**
     * Creates an OPEN ticket in an active category and assigns it automatically (see {@link #chooseAssignee}).
     *
     * @return the id of the new ticket
     */
    public Long createTicket(@Valid CreateTicketCmd cmd) {
        if (!categoryCatalog.isActiveCategory(cmd.categoryId())) {
            throw new InvalidTicketCategoryException(cmd.categoryId());
        }
        var imageTypes = TicketImages.validate(cmd.images());
        var ticket = new TicketEntity();
        ticket.setTitle(cmd.title().trim());
        ticket.setDescription(cmd.description().trim());
        ticket.setPriority(cmd.priority());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setCategoryId(cmd.categoryId());
        ticket.setCreatedBy(cmd.createdBy());
        ticket.setAssignedTo(chooseAssignee(cmd.categoryId()).orElse(null));
        var saved = ticketRepository.save(ticket);
        for (int i = 0; i < cmd.images().size(); i++) {
            var image = cmd.images().get(i);
            attachmentRepository.save(new TicketAttachmentEntity(
                    saved.getId(), TicketImages.cleanFileName(image.fileName()), imageTypes.get(i), image.data()));
        }
        if (!cmd.images().isEmpty()) {
            LOG.info(
                    "Ticket #{}: {} image(s) attached",
                    saved.getId(),
                    cmd.images().size());
        }
        if (saved.getAssignedTo() == null) {
            LOG.warn(
                    "Ticket #{} created by user {} in category {} with no active staff to handle it; left unassigned",
                    saved.getId(),
                    cmd.createdBy(),
                    cmd.categoryId());
        } else {
            LOG.info(
                    "Ticket #{} created by user {} in category {} ({}), assigned to staff {}",
                    saved.getId(),
                    cmd.createdBy(),
                    cmd.categoryId(),
                    cmd.priority(),
                    saved.getAssignedTo());
        }
        ticketEvents.publishEvent(new TicketCreatedEvent(TicketSnapshot.of(saved), cmd.createdBy()));
        return saved.getId();
    }

    /**
     * A page of the tickets the user raised or is assigned, optionally only those in one status. Sorts by the
     * columns the list offers ({@link #SORTABLE}), newest first otherwise, with the id last for a stable order
     * across pages.
     */
    public FoundTickets findTickets(TicketScope scope, Long userId, @Nullable TicketStatus status, TicketRange range) {
        var stable = pageable(range);
        var page = switch (scope) {
            case RAISED_BY ->
                status == null
                        ? ticketRepository.findByCreatedBy(userId, stable)
                        : ticketRepository.findByCreatedByAndStatus(userId, status, stable);
            case ASSIGNED_TO ->
                status == null
                        ? ticketRepository.findByAssignedTo(userId, stable)
                        : ticketRepository.findByAssignedToAndStatus(userId, status, stable);
        };
        return toSummaries(page);
    }

    /** A page of every ticket matching the filter, sorted as {@link #findTickets}. */
    public FoundTickets findAllTickets(TicketFilter filter, TicketRange range) {
        return toSummaries(ticketRepository.findAll(filter.toSpecification(), pageable(range)));
    }

    /**
     * The ticket, if the principal may view it ({@code AccessPolicy#canViewTicket}). A ticket the principal
     * may not view is reported as not found, so its existence does not leak.
     */
    public TicketDetails getTicket(Long id, Object principal) {
        var t = ticketRepository
                .findById(id)
                .filter(ticket -> accessPolicy.canViewTicket(principal, ticket.getCreatedBy(), ticket.getAssignedTo()))
                .orElseThrow(() -> new TicketNotFoundException("Ticket #" + id + " not found"));
        var category = categoryCatalog.findAllCategories().stream()
                .filter(c -> c.id().equals(t.getCategoryId()))
                .map(TicketDesk::categoryLabel)
                .findFirst()
                .orElse("Unknown");
        var names = userAccounts.findNamesByIds(Stream.of(t.getCreatedBy(), t.getAssignedTo())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        return new TicketDetails(
                t.getId(),
                t.getTitle(),
                t.getDescription(),
                t.getCategoryId(),
                category,
                t.getPriority(),
                t.getStatus(),
                t.getCreatedBy(),
                names.getOrDefault(t.getCreatedBy(), "Unknown"),
                t.getAssignedTo(),
                t.getAssignedTo() == null ? null : names.get(t.getAssignedTo()),
                t.getCreatedAt(),
                t.getUpdatedAt() == null ? t.getCreatedAt() : t.getUpdatedAt(),
                t.getResolvedAt(),
                t.getClosedAt());
    }

    /**
     * Moves the ticket from {@code expected} to {@code target} along the workflow
     * ({@link TicketStatus#nextStatuses}). ADMIN may move any ticket, STAFF only those assigned to them; others get
     * not-found, as on the details page. Fails when the ticket is no longer in {@code expected} (someone else
     * changed it meanwhile) or the move is not allowed. Records when the ticket was resolved and closed; reopening
     * clears the resolution time.
     */
    public void changeStatus(Long id, TicketStatus expected, TicketStatus target, Object principal) {
        var t = ticketRepository
                .findById(id)
                .filter(ticket -> accessPolicy.canViewTicket(principal, ticket.getCreatedBy(), ticket.getAssignedTo()))
                .orElseThrow(() -> new TicketNotFoundException("Ticket #" + id + " not found"));
        if (!accessPolicy.canUpdateTicketStatus(principal, t.getAssignedTo())) {
            throw new AccessDeniedException("You cannot change the status of ticket #" + id);
        }
        if (t.getStatus() != expected) {
            LOG.warn(
                    "Status change on ticket #{} refused: user {} saw {} but it is now {}",
                    id,
                    userIdOf(principal),
                    expected,
                    t.getStatus());
            throw new InvalidStatusTransitionException(
                    "Ticket #" + id + " is now " + t.getStatus().getLabel() + "; review it and try again");
        }
        if (!expected.canMoveTo(target)) {
            LOG.warn("Status change on ticket #{} refused: {} -> {} is not allowed", id, expected, target);
            throw new InvalidStatusTransitionException(
                    "A ticket that is " + expected.getLabel() + " cannot be moved to " + target.getLabel());
        }
        var now = clock.instant();
        switch (target) {
            case RESOLVED -> t.setResolvedAt(now);
            case CLOSED -> t.setClosedAt(now);
            case IN_PROGRESS, OPEN -> t.setResolvedAt(null);
        }
        t.setStatus(target);
        LOG.info("Ticket #{} moved {} -> {} by user {}", id, expected, target, userIdOf(principal));
        ticketEvents.publishEvent(new TicketStatusChangedEvent(TicketSnapshot.of(t), expected, userIdOf(principal)));
    }

    /**
     * Assigns the ticket to an active staff member, whether or not they handle its category. A CLOSED
     * ticket keeps its assignee.
     *
     * @return {@code false} when the ticket was already assigned to that staff member
     */
    public boolean assignTicket(Long id, Long staffId) {
        var t = ticketRepository
                .findById(id)
                .orElseThrow(() -> new TicketNotFoundException("Ticket #" + id + " not found"));
        if (t.getStatus() == TicketStatus.CLOSED) {
            LOG.warn("Assignment of closed ticket #{} to staff {} refused", id, staffId);
            throw new InvalidStatusTransitionException("Ticket #" + id + " is closed and cannot be reassigned");
        }
        if (!staffDirectory.isActiveStaff(staffId)) {
            LOG.warn("Assignment of ticket #{} refused: user {} is not an active staff member", id, staffId);
            throw new InvalidAssigneeException(staffId);
        }
        if (staffId.equals(t.getAssignedTo())) {
            LOG.debug("Ticket #{} already assigned to staff {}; nothing to do", id, staffId);
            return false;
        }
        var previous = t.getAssignedTo();
        t.setAssignedTo(staffId);
        LOG.info(
                "Ticket #{} reassigned from {} to staff {} by user {}",
                id,
                previous == null ? "nobody" : "staff " + previous,
                staffId,
                AuthUtils.getCurrentUserId());
        ticketEvents.publishEvent(
                new TicketAssignedEvent(TicketSnapshot.of(t), previous, AuthUtils.getCurrentUserId()));
        return true;
    }

    /**
     * Updates the ticket's title, description, priority and category. The category must be active, or
     * the one the ticket already has (so a ticket in a deactivated category can still be edited). Changing the
     * category does not reassign the ticket. Saving the details it already has does nothing.
     */
    public void updateTicket(@Valid UpdateTicketCmd cmd) {
        var t = ticketRepository
                .findById(cmd.id())
                .orElseThrow(() -> new TicketNotFoundException("Ticket #" + cmd.id() + " not found"));
        if (!cmd.categoryId().equals(t.getCategoryId()) && !categoryCatalog.isActiveCategory(cmd.categoryId())) {
            LOG.warn("Update of ticket #{} refused: category {} is not active", cmd.id(), cmd.categoryId());
            throw new InvalidTicketCategoryException(cmd.categoryId());
        }
        if (!t.changeDetails(cmd.title(), cmd.description(), cmd.priority(), cmd.categoryId())) {
            LOG.debug("Ticket #{} already has these details; nothing to do", cmd.id());
            return;
        }
        LOG.info(
                "Ticket #{} details updated by user {} (priority {}, category {})",
                cmd.id(),
                AuthUtils.getCurrentUserId(),
                cmd.priority(),
                cmd.categoryId());
        ticketEvents.publishEvent(new TicketUpdatedEvent(TicketSnapshot.of(t), AuthUtils.getCurrentUserId()));
    }

    /** The ticket's image attachments without their bytes, if the principal may view the ticket. */
    public List<AttachmentView> findAttachments(Long ticketId, Object principal) {
        loadVisible(ticketId, principal);
        return attachmentRepository.findViewsByTicketId(ticketId);
    }

    /** One attachment's bytes; not found unless the principal may view its ticket. */
    public AttachmentContent getAttachment(Long ticketId, Long attachmentId, Object principal) {
        loadVisible(ticketId, principal);
        return attachmentRepository
                .findByIdAndTicketId(attachmentId, ticketId)
                .map(a -> new AttachmentContent(a.getFileName(), a.getContentType(), a.getData()))
                .orElseThrow(() -> new TicketNotFoundException("Attachment " + attachmentId + " not found"));
    }

    /** The ticket's comments, oldest first, if the principal may view the ticket. */
    public List<CommentView> findComments(Long ticketId, Object principal) {
        var ticket = loadVisible(ticketId, principal);
        var comments = commentRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId);
        var names = userAccounts.findNamesByIds(
                comments.stream().map(CommentEntity::getAuthorId).collect(Collectors.toSet()));
        return comments.stream()
                .map(c -> new CommentView(
                        c.getId(),
                        names.getOrDefault(c.getAuthorId(), "Unknown"),
                        c.getAuthorId().equals(ticket.getCreatedBy()),
                        c.getContent(),
                        c.getCreatedAt()))
                .toList();
    }

    /**
     * Adds a comment by {@code authorId}. ADMIN may comment on any ticket, STAFF on tickets assigned to
     * them and USER on tickets they raised ({@code AccessPolicy#canComment}); others get not-found, as on the
     * details page. A CLOSED ticket takes no more comments.
     */
    public void addComment(@Valid AddCommentCmd cmd, Object principal) {
        var ticketId = cmd.ticketId();
        var authorId = cmd.authorId();
        var ticket = loadVisible(ticketId, principal);
        if (!accessPolicy.canComment(principal, ticket.getCreatedBy(), ticket.getAssignedTo())) {
            throw new AccessDeniedException("You cannot comment on ticket #" + ticketId);
        }
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            LOG.warn("Comment by user {} on closed ticket #{} refused", authorId, ticketId);
            throw new InvalidStatusTransitionException("Ticket #" + ticketId + " is closed and takes no more comments");
        }
        var comment = new CommentEntity();
        comment.setTicketId(ticketId);
        comment.setAuthorId(authorId);
        comment.setContent(cmd.content().trim());
        commentRepository.save(comment);
        LOG.info("Comment {} added to ticket #{} by user {}", comment.getId(), ticketId, authorId);
        ticketEvents.publishEvent(
                new TicketCommentAddedEvent(TicketSnapshot.of(ticket), comment.getContent(), authorId));
    }

    private static @Nullable Long userIdOf(Object principal) {
        return principal instanceof SecurityUser user ? user.getId() : null;
    }

    private TicketEntity loadVisible(Long id, Object principal) {
        return ticketRepository
                .findById(id)
                .filter(ticket -> accessPolicy.canViewTicket(principal, ticket.getCreatedBy(), ticket.getAssignedTo()))
                .orElseThrow(() -> new TicketNotFoundException("Ticket #" + id + " not found"));
    }

    /**
     * When a staff member is deactivated, each of their OPEN and IN_PROGRESS tickets goes to another
     * active staff member handling its category (the same rule as for new tickets), or is left unassigned for an
     * ADMIN when nobody does. RESOLVED and CLOSED tickets keep the assignee as a record of who did the work.
     * Runs in the deactivating transaction.
     *
     * @return the number of tickets reassigned or unassigned
     */
    public int onStaffDeactivated(StaffDeactivatedEvent event) {
        var tickets = ticketRepository.findByAssignedToAndStatusInOrderByIdAsc(event.staffId(), ACTIVE_STATUSES);
        LOG.info("Staff {} deactivated; handing over {} open ticket(s)", event.staffId(), tickets.size());
        for (var t : tickets) {
            var previous = t.getAssignedTo();
            t.setAssignedTo(chooseAssignee(t.getCategoryId()).orElse(null));
            ticketRepository.flush(); // so the next ticket's choice sees this one's workload
            if (t.getAssignedTo() == null) {
                LOG.warn(
                        "Ticket #{} left unassigned: no other active staff handles category {}",
                        t.getId(),
                        t.getCategoryId());
            } else {
                LOG.info("Ticket #{} handed over from staff {} to staff {}", t.getId(), previous, t.getAssignedTo());
            }
            ticketEvents.publishEvent(new TicketAssignedEvent(TicketSnapshot.of(t), previous, null));
        }
        return tickets.size();
    }

    /**
     * Creates a ticket raised by {@code createdBy} for another component, assigned automatically as from the New
     * Ticket page. The caller's boundary checks that the user may create tickets.
     *
     * @return the id of the new ticket
     * @throws InactiveCategoryException when the category is unknown or not active
     */
    public Long createTicket(
            String title, String description, TicketPriority priority, Long categoryId, Long createdBy) {
        try {
            return createTicket(new CreateTicketCmd(title, description, priority, categoryId, createdBy));
        } catch (InvalidTicketCategoryException e) {
            throw new InactiveCategoryException(categoryId, e);
        }
    }

    /** Whether any ticket exists at all. */
    public boolean hasAnyTickets() {
        return ticketRepository.count() > 0;
    }

    /** Number of tickets per status in the user's list, every status present (zero when none). */
    public Map<TicketStatus, Long> countByStatus(TicketScope scope, Long userId) {
        var counts = new EnumMap<TicketStatus, Long>(TicketStatus.class);
        for (var s : TicketStatus.values()) {
            counts.put(s, 0L);
        }
        var rows = switch (scope) {
            case RAISED_BY -> ticketRepository.countByStatusForCreator(userId);
            case ASSIGNED_TO -> ticketRepository.countByStatusForAssignee(userId);
        };
        rows.forEach(c -> counts.put(c.getStatus(), c.getTickets()));
        return counts;
    }

    private static Pageable pageable(TicketRange range) {
        var sort = range.sortBy() != null && SORTABLE.contains(range.sortBy())
                ? Sort.by(range.ascending() ? Sort.Direction.ASC : Sort.Direction.DESC, range.sortBy())
                : DEFAULT_SORT;
        return PageRequest.of(range.page(), range.size(), sort.and(Sort.by(Sort.Order.desc("id"))));
    }

    /**
     * Tickets keep a category that is deactivated later (it only stops taking new tickets), labelled so
     * an ADMIN can recategorise them.
     */
    private static String categoryLabel(Category c) {
        return c.active() ? c.name() : c.name() + " (inactive)";
    }

    /** Resolves category and user names with one lookup each for the whole page. */
    private FoundTickets toSummaries(Page<TicketEntity> page) {
        var categoryNames = categoryCatalog.findAllCategories().stream()
                .collect(Collectors.toMap(Category::id, TicketDesk::categoryLabel));
        var userIds = page.stream()
                .flatMap(t -> Stream.of(t.getCreatedBy(), t.getAssignedTo()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        var userNames = userAccounts.findNamesByIds(userIds);
        return new FoundTickets(
                page.map(t -> new TicketSummary(
                                t.getId(),
                                t.getTitle(),
                                categoryNames.getOrDefault(t.getCategoryId(), "Unknown"),
                                t.getPriority(),
                                t.getStatus(),
                                userNames.getOrDefault(t.getCreatedBy(), "Unknown"),
                                t.getAssignedTo() == null ? null : userNames.get(t.getAssignedTo()),
                                t.getCreatedAt(),
                                t.getUpdatedAt() == null ? t.getCreatedAt() : t.getUpdatedAt()))
                        .getContent(),
                page.getTotalElements());
    }

    /**
     * The active staff member handling the category with the fewest OPEN and IN_PROGRESS tickets; on a tie, the
     * one with the lowest id. Empty when nobody active handles the category: the ticket stays unassigned until
     * an ADMIN assigns it.
     */
    private Optional<Long> chooseAssignee(Long categoryId) {
        var candidates = staffDirectory.findActiveStaffIdsHandling(categoryId);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        var workload = ticketRepository.countByAssignee(candidates, ACTIVE_STATUSES).stream()
                .collect(Collectors.toMap(
                        TicketRepository.StaffWorkload::getStaffId, TicketRepository.StaffWorkload::getTickets));
        LOG.debug("Choosing assignee for category {} from {} with workload {}", categoryId, candidates, workload);
        return candidates.stream()
                .min(Comparator.<Long>comparingLong(id -> workload.getOrDefault(id, 0L))
                        .thenComparing(Comparator.naturalOrder()));
    }
}
