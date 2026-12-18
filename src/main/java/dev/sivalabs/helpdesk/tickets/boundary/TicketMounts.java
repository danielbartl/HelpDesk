package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the ticket pages and the attached images live. */
@Component
class TicketMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/tickets", AllTicketsPage.class);
        application.mountPage("/tickets/mine", MyTicketsPage.class);
        application.mountPage("/tickets/assigned", AssignedTicketsPage.class);
        application.mountPage("/tickets/new", NewTicketPage.class);
        application.mountPage("/tickets/${id}", TicketPage.class);
        application.mountPage("/tickets/${id}/edit", EditTicketPage.class);
        application.mountResource("/tickets/${id}/attachments/${attachmentId}", TicketImageResource.REFERENCE);
    }
}
