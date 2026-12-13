package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.components.SwIcon;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;

/**
 * The button-styled link above a list that opens its add page: {@code <a wicket:id="add"><i wicket:id="icon"></i>Add
 * …</a>}, the text in the markup.
 */
public class AddLink extends BookmarkablePageLink<Void> {

    public <P extends Page> AddLink(String id, Class<P> addPage) {
        super(id, addPage);
        add(Sw.Behaviors.button());
        add(new SwIcon("icon", "plus"));
    }
}
