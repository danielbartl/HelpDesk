package dev.sivalabs.helpdesk.tickets.entity;

import java.util.List;

/** The tickets of one {@link TicketRange}, and how many tickets the whole list has. */
public record FoundTickets(List<TicketSummary> tickets, long total) {}
