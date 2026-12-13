package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.components.form.SwEmailField;
import dev.jbaby.shadwick.components.form.SwPasswordField;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.validation.validator.EmailAddressValidator;

/**
 * Fields for forms whose rules are a use case's command (see {@link FieldErrors}). Wicket's email and password inputs
 * bring rules of their own; a failing Wicket rule stops the submit before the command is checked, so the form would
 * show its errors over several submits. These fields keep the input type and leave the rules to the command.
 */
public final class CommandFields {
    private CommandFields() {}

    /** An email input with the browser's email keyboard but no Wicket email rule. */
    public static SwEmailField email(String id, String label) {
        var field = new SwEmailField(id, label).addToInput(AttributeModifier.replace("autocomplete", "off"));
        field.getInput().remove(EmailAddressValidator.getInstance());
        return field;
    }

    /** A password input for a new account's initial password, not required by Wicket itself. */
    public static SwPasswordField newPassword(String id, String label) {
        var field = new SwPasswordField(id, label)
                .setDescription("At least 8 characters.")
                .addToInput(AttributeModifier.replace("autocomplete", "new-password"));
        field.getInput().setRequired(false);
        return field;
    }
}
