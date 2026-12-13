package dev.sivalabs.helpdesk.tickets.entity;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/** An ADMIN edited a ticket's title, description, priority or category. */
@NamedInterface("events")
public record TicketUpdatedEvent(
        TicketSnapshot ticket, @Nullable Long actorId) implements TicketEvent {}
