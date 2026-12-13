package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;

/** A ticket's status, filled while it still needs work. */
class StatusBadge extends SwBadge {

    StatusBadge(String id, TicketStatus status) {
        super(id, status.getLabel(), variantOf(status));
    }

    static BadgeBehavior.Variant variantOf(TicketStatus status) {
        return switch (status) {
            case OPEN -> BadgeBehavior.Variant.DEFAULT;
            case IN_PROGRESS -> BadgeBehavior.Variant.SECONDARY;
            case RESOLVED, CLOSED -> BadgeBehavior.Variant.OUTLINE;
        };
    }
}
