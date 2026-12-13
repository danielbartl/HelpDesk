package dev.sivalabs.helpdesk.tickets.control;

/** The chosen assignee is not an active staff member. */
public class InvalidAssigneeException extends RuntimeException {
    InvalidAssigneeException(Long staffId) {
        super("User #" + staffId + " is not an active staff member");
    }
}
