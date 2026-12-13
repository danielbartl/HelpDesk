package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwIcon;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.categories.boundary.CategoryAPI;
import dev.sivalabs.helpdesk.categories.boundary.CategoryDto;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.staff.control.StaffService;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** `list-staff`, `deactivate-staff-member` and `activate-staff-member`, for ADMIN. */
public class StaffPage extends HelpDeskPage {
    private static final String NONE = "-";

    @SpringBean
    private StaffService staffService;

    @SpringBean
    private CategoryAPI categoryAPI;

    private final IModel<List<StaffMember>> staffMembers =
            LoadableDetachableModel.of(() -> staffService.findStaffMembers());

    private final IModel<Map<Long, String>> categoryNames = LoadableDetachableModel.of(() ->
            categoryAPI.findAllCategories().stream().collect(Collectors.toMap(CategoryDto::id, CategoryDto::name)));

    public StaffPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Staff";
    }

    @Override
    protected String navigationPath() {
        return "/admin/staff";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        add(addLink(), table(), empty());
    }

    private BookmarkablePageLink<Void> addLink() {
        var link = new BookmarkablePageLink<Void>("add", AddStaffMemberPage.class);
        link.add(Sw.Behaviors.button());
        link.add(new SwIcon("icon", "plus"));
        return link;
    }

    private SwTable table() {
        var table = new SwTable("table") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(!staffMembers.getObject().isEmpty());
            }
        };
        table.add(new ListView<>("rows", staffMembers) {
            @Override
            protected void populateItem(ListItem<StaffMember> item) {
                populateRow(item, item.getModelObject());
            }
        });
        return table;
    }

    private void populateRow(ListItem<StaffMember> item, StaffMember member) {
        item.add(new Label("name", member.name()));
        item.add(new Label("email", member.email()));
        item.add(new Label("mobile", Objects.requireNonNullElse(member.mobile(), NONE)));
        item.add(categories(member));
        item.add(new Label("noCategories", "None")
                .setVisible(member.categoryIds().isEmpty()));
        item.add(
                member.active()
                        ? new SwBadge("status", "Active", BadgeBehavior.Variant.SECONDARY)
                        : new SwBadge("status", "Inactive", BadgeBehavior.Variant.OUTLINE));
        item.add(new Label("createdAt", createdOn(member)));
        item.add(new BookmarkablePageLink<Void>(
                        "edit", EditStaffMemberPage.class, new PageParameters().set("id", member.id()))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL)));
        item.add(toggleForm(member));
    }

    /** The names of the categories the staff member handles, in alphabetical order. */
    private ListView<String> categories(StaffMember member) {
        var names = member.categoryIds().stream()
                .map(id -> categoryNames.getObject().getOrDefault(id, "#" + id))
                .sorted(Comparator.naturalOrder())
                .toList();
        return new ListView<>("categories", names) {
            @Override
            protected void populateItem(ListItem<String> item) {
                item.add(new SwBadge("category", item.getModelObject(), BadgeBehavior.Variant.OUTLINE));
            }
        };
    }

    private String createdOn(StaffMember member) {
        return DateTimeFormatter.ofPattern("dd MMM yyyy", getLocale())
                .withZone(ZoneId.systemDefault())
                .format(member.createdAt());
    }

    private Form<Void> toggleForm(StaffMember member) {
        var form = new Form<Void>("toggle");
        var button = new Button("toggleButton") {
            @Override
            public void onSubmit() {
                toggle(member);
            }
        };
        button.add(Sw.Behaviors.button(
                        member.active() ? ButtonBehavior.Variant.DESTRUCTIVE : ButtonBehavior.Variant.SECONDARY)
                .setSize(ButtonBehavior.Size.SMALL));
        button.add(new Label("toggleLabel", member.active() ? "Deactivate" : "Activate"));
        form.add(button);
        return form;
    }

    private void toggle(StaffMember member) {
        staffService.setStaffActive(member.id(), !member.active());
        getSession()
                .success(
                        member.active()
                                ? "Staff member deactivated; their open tickets were reassigned"
                                : "Staff member activated");
        setResponsePage(StaffPage.class);
    }

    private SwEmptyState empty() {
        var empty = new SwEmptyState("empty", "No staff yet") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(staffMembers.getObject().isEmpty());
            }
        };
        empty.setIcon("users").setHeadingLevel(2);
        return empty;
    }

    @Override
    protected void onDetach() {
        staffMembers.detach();
        categoryNames.detach();
        super.onDetach();
    }
}
