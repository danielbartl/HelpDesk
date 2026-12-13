package dev.sivalabs.helpdesk.tickets.entity;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/** A ticket was raised (and, when someone handles its category, assigned automatically). */
@NamedInterface("events")
public record TicketCreatedEvent(
        TicketSnapshot ticket, @Nullable Long actorId) implements TicketEvent {}
