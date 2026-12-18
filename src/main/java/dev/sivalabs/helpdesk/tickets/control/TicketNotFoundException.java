package dev.sivalabs.helpdesk.tickets.control;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** No ticket has the id asked for, or the user may not see it; or the ticket has no such attachment. A page that lets it through answers 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class TicketNotFoundException extends RuntimeException {
    public TicketNotFoundException(String message) {
        super(message);
    }
}
