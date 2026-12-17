package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.shell.boundary.ActiveBadge;
import dev.sivalabs.helpdesk.shell.boundary.AddLink;
import dev.sivalabs.helpdesk.shell.boundary.DateLabel;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.ToggleActiveForm;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.staff.control.StaffService;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.basic.Label;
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
    private CategoryCatalog categoryCatalog;

    private IModel<List<StaffMember>> staffMembers;

    private IModel<Map<Long, String>> categoryNames;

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
        staffMembers = LoadableDetachableModel.of(() -> staffService.findStaffMembers());
        categoryNames = LoadableDetachableModel.of(() ->
                categoryCatalog.findAllCategories().stream().collect(Collectors.toMap(Category::id, Category::name)));
        add(addLink(), table(rows()), empty());
    }

    private Component addLink() {
        return new AddLink("add", AddStaffMemberPage.class);
    }

    private Component table(Component rows) {
        return new SwTable("table").add(rows).add(new VisibleWhen(staffMembers.map(list -> !list.isEmpty())));
    }

    private Component rows() {
        return new ListView<>("rows", staffMembers) {
            @Override
            protected void populateItem(ListItem<StaffMember> row) {
                var member = row.getModelObject();
                row.add(
                        name(member),
                        email(member),
                        mobile(member),
                        categories(member),
                        noCategories(member),
                        status(member),
                        createdAt(member),
                        edit(member),
                        toggle(member));
            }
        };
    }

    private Component name(StaffMember member) {
        return new Label("name", member.name());
    }

    private Component email(StaffMember member) {
        return new Label("email", member.email());
    }

    private Component mobile(StaffMember member) {
        return new Label("mobile", Objects.requireNonNullElse(member.mobile(), NONE));
    }

    /** The names of the categories the staff member handles, in alphabetical order. */
    private Component categories(StaffMember member) {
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

    private Component noCategories(StaffMember member) {
        return new Label("noCategories", "None").setVisible(member.categoryIds().isEmpty());
    }

    private Component status(StaffMember member) {
        return new ActiveBadge("status", member.active());
    }

    private Component createdAt(StaffMember member) {
        return new DateLabel("createdAt", member.createdAt());
    }

    private Component edit(StaffMember member) {
        return new BookmarkablePageLink<Void>(
                        "edit", EditStaffMemberPage.class, new PageParameters().set("id", member.id()))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL));
    }

    private Component toggle(StaffMember member) {
        return new ToggleActiveForm("toggle", member.active(), () -> {
            staffService.setStaffActive(member.id(), !member.active());
            getSession()
                    .success(
                            member.active()
                                    ? "Staff member deactivated; their open tickets were reassigned"
                                    : "Staff member activated");
            setResponsePage(StaffPage.class);
        });
    }

    private Component empty() {
        return new SwEmptyState("empty", "No staff yet")
                .setIcon("users")
                .setHeadingLevel(2)
                .add(new VisibleWhen(staffMembers.map(List::isEmpty)));
    }

    /** The rows read the names directly, so no component detaches them. */
    @Override
    protected void onDetach() {
        categoryNames.detach();
        super.onDetach();
    }
}
