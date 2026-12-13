package dev.sivalabs.helpdesk.tickets.entity;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/**
 * A ticket's assignee changed: by an ADMIN, or by the system when the previous assignee was deactivated. The new
 * assignee is {@code ticket().assignedTo()}, {@code null} when nobody could take it.
 */
@NamedInterface("events")
public record TicketAssignedEvent(
        TicketSnapshot ticket,
        @Nullable Long previousAssigneeId,
        @Nullable Long actorId) implements TicketEvent {}
