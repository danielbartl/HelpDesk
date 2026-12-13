package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwIcon;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.residents.control.ResidentService;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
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

    private final IModel<List<Resident>> residents = LoadableDetachableModel.of(() -> residentService.findResidents());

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
        add(addLink(), table(), empty());
    }

    private BookmarkablePageLink<Void> addLink() {
        var link = new BookmarkablePageLink<Void>("add", AddResidentPage.class);
        link.add(Sw.Behaviors.button());
        link.add(new SwIcon("icon", "plus"));
        return link;
    }

    private SwTable table() {
        var table = new SwTable("table") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(!residents.getObject().isEmpty());
            }
        };
        table.add(new ListView<>("rows", residents) {
            @Override
            protected void populateItem(ListItem<Resident> item) {
                populateRow(item, item.getModelObject());
            }
        });
        return table;
    }

    private void populateRow(ListItem<Resident> item, Resident resident) {
        item.add(new Label("name", resident.name()));
        item.add(new Label("email", resident.email()));
        item.add(new Label("flatNumber", Objects.requireNonNullElse(resident.flatNumber(), NONE)));
        item.add(new Label("mobile", Objects.requireNonNullElse(resident.mobile(), NONE)));
        item.add(
                resident.active()
                        ? new SwBadge("status", "Active", BadgeBehavior.Variant.SECONDARY)
                        : new SwBadge("status", "Inactive", BadgeBehavior.Variant.OUTLINE));
        item.add(new Label("createdAt", createdOn(resident)));
    }

    private String createdOn(Resident resident) {
        return DateTimeFormatter.ofPattern("dd MMM yyyy", getLocale())
                .withZone(ZoneId.systemDefault())
                .format(resident.createdAt());
    }

    private SwEmptyState empty() {
        var empty = new SwEmptyState("empty", "No residents yet") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(residents.getObject().isEmpty());
            }
        };
        empty.setIcon("users").setHeadingLevel(2);
        return empty;
    }

    @Override
    protected void onDetach() {
        residents.detach();
        super.onDetach();
    }
}
