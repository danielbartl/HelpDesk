package dev.sivalabs.helpdesk.tickets.entity;

import org.springframework.modulith.NamedInterface;

@NamedInterface("events")
public enum TicketPriority {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical");

    private final String label;

    TicketPriority(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
