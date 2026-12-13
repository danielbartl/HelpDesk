package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.shell.boundary.AddLink;
import org.apache.wicket.markup.html.panel.Panel;

/** "New Ticket", above a list or in its empty state. */
class NewTicketButton extends Panel {

    NewTicketButton(String id) {
        super(id);
        add(new AddLink("link", NewTicketPage.class));
    }
}
