package dev.sivalabs.helpdesk.staff.control;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** No staff member has the id asked for. A page that lets it through answers 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class StaffMemberNotFoundException extends RuntimeException {
    public StaffMemberNotFoundException(String message) {
        super(message);
    }
}
