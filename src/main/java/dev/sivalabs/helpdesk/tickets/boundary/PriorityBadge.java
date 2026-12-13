package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;

/** A ticket's priority, louder the more urgent it is. */
class PriorityBadge extends SwBadge {

    PriorityBadge(String id, String label, TicketPriority priority) {
        super(id, label, variantOf(priority));
    }

    static BadgeBehavior.Variant variantOf(TicketPriority priority) {
        return switch (priority) {
            case CRITICAL -> BadgeBehavior.Variant.DESTRUCTIVE;
            case HIGH -> BadgeBehavior.Variant.DEFAULT;
            case MEDIUM, LOW -> BadgeBehavior.Variant.OUTLINE;
        };
    }
}
