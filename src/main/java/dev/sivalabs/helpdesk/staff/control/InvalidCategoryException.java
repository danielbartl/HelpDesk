package dev.sivalabs.helpdesk.staff.control;

/** A staff member was given a category they don't handle yet and that is inactive (R3.3). */
public class InvalidCategoryException extends RuntimeException {
    InvalidCategoryException() {
        super("One or more selected categories are not available");
    }
}
