package dev.sivalabs.helpdesk.tickets.control;

/** The ticket cannot move to the requested status from the one it is in (now). */
public class InvalidStatusTransitionException extends RuntimeException {
    InvalidStatusTransitionException(String message) {
        super(message);
    }
}
