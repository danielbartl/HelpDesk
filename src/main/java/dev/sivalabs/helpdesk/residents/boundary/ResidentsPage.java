package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.residents.control.ResidentService;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.shell.boundary.ActiveBadge;
import dev.sivalabs.helpdesk.shell.boundary.AddLink;
import dev.sivalabs.helpdesk.shell.boundary.DateLabel;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import java.util.List;
import java.util.Objects;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** `list-residents`, for ADMIN. */
public class ResidentsPage extends HelpDeskPage {
    private static final String NONE = "-";

    @SpringBean
    private ResidentService residentService;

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
        residents = LoadableDetachableModel.of(() -> residentService.findResidents());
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
                        createdAt(resident));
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

    private Component empty() {
        return new SwEmptyState("empty", "No residents yet")
                .setIcon("users")
                .setHeadingLevel(2)
                .add(new VisibleWhen(residents.map(List::isEmpty)));
    }
}
