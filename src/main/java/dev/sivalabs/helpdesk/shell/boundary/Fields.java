package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.components.form.SwDropdownChoice;
import dev.jbaby.shadwick.components.form.SwEmailField;
import dev.jbaby.shadwick.components.form.SwPasswordField;
import dev.jbaby.shadwick.components.form.SwTelField;
import dev.jbaby.shadwick.components.form.SwTextArea;
import dev.jbaby.shadwick.components.form.SwTextField;
import java.util.List;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.form.IChoiceRenderer;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;

/**
 * Shadwick fields as HelpDesk's forms use them: the browser doesn't autocomplete what an admin types about someone
 * else, and where a use case's command has the rules (see {@link FieldErrors}) the fields bring none of their own.
 * The email and password fields have rules by default; a failing field rule stops the submit before the command is
 * checked, so the form would show its errors over several submits.
 */
public final class Fields {
    private Fields() {}

    public static SwTextField<String> text(String id, String label) {
        return new SwTextField<String>(id, label).addToInput(noAutocomplete());
    }

    /** An email input with the browser's email keyboard but no address rule of its own. */
    public static SwEmailField email(String id, String label) {
        return new SwEmailField(id, label).setAddressValidation(false).addToInput(noAutocomplete());
    }

    /** A password input for a new account's initial password, not required by the field itself. */
    public static SwPasswordField newPassword(String id, String label) {
        return new SwPasswordField(id, label)
                .setRequired(false)
                .setDescription("At least 8 characters.")
                .addToInput(AttributeModifier.replace("autocomplete", "new-password"));
    }

    public static SwTelField tel(String id, String label) {
        return new SwTelField(id, label).addToInput(noAutocomplete());
    }

    public static SwTextArea<String> textArea(String id, String label) {
        return new SwTextArea<String>(id, label).addToInput(AttributeModifier.replace("rows", "3"));
    }

    /**
     * A native select whose empty option reads {@code prompt}: "All statuses" where choosing nothing is valid
     * ({@code getInput().setNullValid(true)}), "Select a category" while nothing is chosen yet otherwise.
     */
    public static <T> SwDropdownChoice<T> select(
            String id,
            String label,
            IModel<? extends List<? extends T>> choices,
            IChoiceRenderer<? super T> renderer,
            String prompt) {
        return new SwDropdownChoice<T>(id, Model.of(label), null, choices, renderer).setPlaceholder(prompt);
    }

    private static AttributeModifier noAutocomplete() {
        return AttributeModifier.replace("autocomplete", "off");
    }
}
