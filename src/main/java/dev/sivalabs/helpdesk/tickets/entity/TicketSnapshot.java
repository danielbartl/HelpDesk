package dev.sivalabs.helpdesk.tickets.entity;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/** The ticket as it was when an event happened, so listeners need not read it back. */
@NamedInterface("events")
public record TicketSnapshot(
        Long id,
        String title,
        TicketStatus status,
        TicketPriority priority,
        Long createdBy,
        @Nullable Long assignedTo) {

    public static TicketSnapshot of(TicketEntity t) {
        return new TicketSnapshot(
                t.getId(), t.getTitle(), t.getStatus(), t.getPriority(), t.getCreatedBy(), t.getAssignedTo());
    }
}
