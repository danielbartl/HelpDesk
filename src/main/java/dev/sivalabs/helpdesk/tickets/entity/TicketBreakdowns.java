package dev.sivalabs.helpdesk.tickets.entity;

import java.util.List;
import org.springframework.modulith.NamedInterface;

/** The number of tickets by status, priority and category. */
@NamedInterface("entity")
public record TicketBreakdowns(
        long total, List<CountByGroup> byStatus, List<CountByGroup> byPriority, List<CountByGroup> byCategory) {}
