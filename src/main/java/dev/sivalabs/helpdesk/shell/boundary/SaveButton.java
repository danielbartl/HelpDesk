package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.Sw;
import org.apache.wicket.markup.html.form.Button;

/**
 * A form's primary submit button, {@code <button wicket:id="save" type="submit">…</button>}: a plain submit, so the
 * form's {@code onSubmit} runs.
 */
public class SaveButton extends Button {

    public SaveButton(String id) {
        super(id);
        add(Sw.Behaviors.button());
    }
}
