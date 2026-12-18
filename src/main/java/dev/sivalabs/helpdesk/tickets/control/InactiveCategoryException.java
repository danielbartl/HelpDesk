package dev.sivalabs.helpdesk.tickets.control;

/** {@link TicketDesk} refused a ticket because its category is unknown or no longer active. */
public class InactiveCategoryException extends RuntimeException {
    InactiveCategoryException(Long categoryId, Throwable cause) {
        super("Category " + categoryId + " is not an active category", cause);
    }
}
