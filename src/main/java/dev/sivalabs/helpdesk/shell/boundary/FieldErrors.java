package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.components.form.BaseSwField;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.Form;

/**
 * Shows the rules a use case rejected next to the fields they concern, so that the rules live once, in the component's
 * control, and the page only names its fields like the command's components.
 */
public final class FieldErrors {
    private FieldErrors() {}

    /**
     * Puts each violation's message on the form field whose id is the violated property's name, or on the form when
     * it has no such field.
     */
    public static void show(Form<?> form, ConstraintViolationException rejection) {
        for (ConstraintViolation<?> violation : rejection.getConstraintViolations()) {
            show(form, propertyOf(violation), violation.getMessage());
        }
    }

    /** Puts the message on the form field with the id, or on the form when it has no such field. */
    public static void show(Form<?> form, String field, String message) {
        Component component = form.get(field);
        if (component instanceof BaseSwField<?, ?, ?> swField) {
            swField.getInput().error(message);
        } else {
            form.error(message);
        }
    }

    private static String propertyOf(ConstraintViolation<?> violation) {
        String name = "";
        for (Path.Node node : violation.getPropertyPath()) {
            name = node.getName();
        }
        return name;
    }
}
