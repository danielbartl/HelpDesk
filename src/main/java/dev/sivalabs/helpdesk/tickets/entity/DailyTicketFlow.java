package dev.sivalabs.helpdesk.tickets.entity;

import java.time.LocalDate;
import org.springframework.modulith.NamedInterface;

/** Tickets created and tickets resolved on one day. */
@NamedInterface("entity")
public record DailyTicketFlow(LocalDate date, long created, long resolved) {}
