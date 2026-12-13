package dev.sivalabs.helpdesk.tickets.entity;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/** Someone commented on a ticket. */
@NamedInterface("events")
public record TicketCommentAddedEvent(
        TicketSnapshot ticket, String comment, @Nullable Long actorId) implements TicketEvent {}
