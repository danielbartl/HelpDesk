package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.shell.boundary.ActiveBadge;
import dev.sivalabs.helpdesk.shell.boundary.AddLink;
import dev.sivalabs.helpdesk.shell.boundary.DateLabel;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.ToggleActiveForm;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import java.util.List;
import java.util.Objects;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** `list-residents`, `deactivate-resident` and `activate-resident`, for ADMIN. */
public class ResidentsPage extends HelpDeskPage {
    private static final String NONE = "-";

    @SpringBean
    private Residents registry;

    private IModel<List<Resident>> residents;

    public ResidentsPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Residents";
    }

    @Override
    protected String navigationPath() {
        return "/admin/residents";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        residents = LoadableDetachableModel.of(() -> registry.findResidents());
        add(addLink(), table(rows()), empty());
    }

    private Component addLink() {
        return new AddLink("add", AddResidentPage.class);
    }

    private Component table(Component rows) {
        return new SwTable("table").add(rows).add(new VisibleWhen(residents.map(list -> !list.isEmpty())));
    }

    private Component rows() {
        return new ListView<>("rows", residents) {
            @Override
            protected void populateItem(ListItem<Resident> row) {
                var resident = row.getModelObject();
                row.add(
                        name(resident),
                        email(resident),
                        flatNumber(resident),
                        mobile(resident),
                        status(resident),
                        createdAt(resident),
                        edit(resident),
                        toggle(resident));
            }
        };
    }

    private Component name(Resident resident) {
        return new Label("name", resident.name());
    }

    private Component email(Resident resident) {
        return new Label("email", resident.email());
    }

    private Component flatNumber(Resident resident) {
        return new Label("flatNumber", Objects.requireNonNullElse(resident.flatNumber(), NONE));
    }

    private Component mobile(Resident resident) {
        return new Label("mobile", Objects.requireNonNullElse(resident.mobile(), NONE));
    }

    private Component status(Resident resident) {
        return new ActiveBadge("status", resident.active());
    }

    private Component createdAt(Resident resident) {
        return new DateLabel("createdAt", resident.createdAt());
    }

    private Component edit(Resident resident) {
        return new BookmarkablePageLink<Void>(
                        "edit", EditResidentPage.class, new PageParameters().set("id", resident.id()))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL));
    }

    private Component toggle(Resident resident) {
        return new ToggleActiveForm("toggle", resident.active(), () -> {
            registry.setResidentActive(resident.id(), !resident.active());
            getSession().success(resident.active() ? "Resident deactivated" : "Resident activated");
            setResponsePage(ResidentsPage.class);
        });
    }

    private Component empty() {
        return new SwEmptyState("empty", "No residents yet")
                .setIcon("users")
                .setHeadingLevel(2)
                .add(new VisibleWhen(residents.map(List::isEmpty)));
    }
}
