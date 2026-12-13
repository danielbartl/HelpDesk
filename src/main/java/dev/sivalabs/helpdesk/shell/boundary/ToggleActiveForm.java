package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import java.io.Serializable;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;

/**
 * A list row's Deactivate or Activate button, in its own form so it posts:
 * {@code <form wicket:id="toggle"><button wicket:id="toggleButton" type="submit"><span wicket:id="toggleLabel">
 * </span></button></form>}.
 */
public class ToggleActiveForm extends Form<Void> {

    /** What the button does when pressed. */
    @FunctionalInterface
    public interface Toggle extends Serializable {
        void run();
    }

    public ToggleActiveForm(String id, boolean active, Toggle toggle) {
        super(id);
        add(button(active, toggle));
    }

    private static Button button(boolean active, Toggle toggle) {
        var button = new Button("toggleButton") {
            @Override
            public void onSubmit() {
                toggle.run();
            }
        };
        button.add(Sw.Behaviors.button(active ? ButtonBehavior.Variant.DESTRUCTIVE : ButtonBehavior.Variant.SECONDARY)
                .setSize(ButtonBehavior.Size.SMALL));
        button.add(new Label("toggleLabel", active ? "Deactivate" : "Activate"));
        return button;
    }
}
