package dev.sivalabs.helpdesk.tickets.entity;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/** A ticket moved from {@code previousStatus} to {@code ticket().status()}. */
@NamedInterface("events")
public record TicketStatusChangedEvent(
        TicketSnapshot ticket,
        TicketStatus previousStatus,
        @Nullable Long actorId) implements TicketEvent {}
