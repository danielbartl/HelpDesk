package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.request.mapper.parameter.PageParameters;

/** A form's Cancel: back to the page it came from, without submitting. */
public class CancelLink extends BookmarkablePageLink<Void> {

    public <P extends Page> CancelLink(String id, Class<P> backTo) {
        this(id, backTo, new PageParameters());
    }

    public <P extends Page> CancelLink(String id, Class<P> backTo, PageParameters parameters) {
        super(id, backTo, parameters);
        add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE));
    }
}
