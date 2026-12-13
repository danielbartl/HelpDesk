package dev.sivalabs.helpdesk.categories.control;

public class CategoryNameAlreadyExistsException extends RuntimeException {
    public CategoryNameAlreadyExistsException(String name) {
        super("A category named " + name + " already exists");
    }
}
