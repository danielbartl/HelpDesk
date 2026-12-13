package dev.sivalabs.helpdesk.shell.boundary;

import org.apache.wicket.Component;
import org.apache.wicket.behavior.Behavior;
import org.apache.wicket.model.IModel;

/** Shows its component only while the condition holds, checked again on every render. */
public class VisibleWhen extends Behavior {
    private final IModel<Boolean> condition;

    public VisibleWhen(IModel<Boolean> condition) {
        this.condition = condition;
    }

    @Override
    public void onConfigure(Component component) {
        super.onConfigure(component);
        component.setVisible(Boolean.TRUE.equals(condition.getObject()));
    }

    @Override
    public void detach(Component component) {
        condition.detach();
        super.detach(component);
    }
}
