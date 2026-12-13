package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;

/** A form's Cancel: back to the page it came from, without submitting. */
public class CancelLink extends BookmarkablePageLink<Void> {

    public <P extends Page> CancelLink(String id, Class<P> backTo) {
        super(id, backTo);
        add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE));
    }
}
