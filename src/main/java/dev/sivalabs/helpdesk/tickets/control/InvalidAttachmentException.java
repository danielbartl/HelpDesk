package dev.sivalabs.helpdesk.tickets.control;

/** The images picked for a ticket break a rule: too many, too large, or not a supported image. */
public class InvalidAttachmentException extends RuntimeException {
    InvalidAttachmentException(String message) {
        super(message);
    }
}
