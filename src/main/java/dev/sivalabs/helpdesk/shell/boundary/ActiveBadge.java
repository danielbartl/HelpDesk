package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.components.SwBadge;

/** "Active" or "Inactive", for anything that can be deactivated. */
public class ActiveBadge extends SwBadge {

    public ActiveBadge(String id, boolean active) {
        super(
                id,
                active ? "Active" : "Inactive",
                active ? BadgeBehavior.Variant.SECONDARY : BadgeBehavior.Variant.OUTLINE);
    }
}
