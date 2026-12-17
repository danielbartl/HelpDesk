package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.behaviors.SelectBehavior;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.TableQuery;
import dev.jbaby.shadwick.components.form.BaseSwField;
import dev.jbaby.shadwick.components.form.SwDropdownChoice;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.staff.boundary.StaffAPI;
import dev.sivalabs.helpdesk.staff.boundary.StaffDto;
import dev.sivalabs.helpdesk.tickets.control.TicketFilter;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;

/**
 * `list-all-tickets`, for ADMIN: every ticket, filtered by status, priority, category and assignee. The filters are in
 * the address ({@code ?status=OPEN&assignee=none}), so a filtered list can be bookmarked and linked to.
 */
public class AllTicketsPage extends HelpDeskPage {
    private static final String UNASSIGNED = "none";

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private CategoryCatalog categoryCatalog;

    @SpringBean
    private StaffAPI staffAPI;

    @SpringBean
    private AccessPolicy accessPolicy;

    private TicketFilter filter;

    private IModel<Filters> filters;

    private IModel<Boolean> anyTickets;

    public AllTicketsPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "All Tickets";
    }

    @Override
    protected String navigationPath() {
        return "/tickets";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        if (!accessPolicy.canViewAllTickets(principal())) {
            throw new AccessDeniedException("Only administrators can view all tickets");
        }
        filter = filterIn(getPageParameters());
        filters = new CompoundPropertyModel<>(Filters.of(filter));
        anyTickets = LoadableDetachableModel.of(() -> ticketService.hasAnyTickets());
        add(
                noTickets(),
                toolbar(filterForm(status(), priority(), category(), assignee(), apply(), clear()), newTicket()),
                tickets());
    }

    private Component noTickets() {
        return new SwEmptyState("noTickets", "No tickets yet", "Tickets raised by residents will show up here.")
                .setContent(new NewTicketButton(SwEmptyState.CONTENT_ID))
                .setIcon("ticket")
                .setHeadingLevel(2)
                .setBorder(true)
                .add(new VisibleWhen(anyTickets.map(any -> !any)));
    }

    private Component toolbar(Component... tools) {
        return new WebMarkupContainer("toolbar").add(tools).add(new VisibleWhen(anyTickets));
    }

    /** Applying the filters opens the list at their address, on its first page and in the same order. */
    private Component filterForm(Component... fields) {
        return new Form<>("filters", filters) {
            @Override
            protected void onSubmit() {
                var unfiltered =
                        new TableQuery(getPageParameters()).forSearch("status", "priority", "category", "assignee");
                setResponsePage(AllTicketsPage.class, filters.getObject().addTo(unfiltered));
            }
        }.add(fields);
    }

    private Component status() {
        return filterField(Fields.select(
                "status",
                "Status",
                Model.ofList(List.of(TicketStatus.values())),
                new LambdaChoiceRenderer<>(TicketStatus::getLabel, TicketStatus::name),
                "All statuses"));
    }

    private Component priority() {
        return filterField(Fields.select(
                "priority",
                "Priority",
                Model.ofList(List.of(TicketPriority.values())),
                new LambdaChoiceRenderer<>(TicketPriority::getLabel, TicketPriority::name),
                "All priorities"));
    }

    /** Every category, an inactive one labelled so: tickets keep a category deactivated since. */
    private Component category() {
        IModel<List<Category>> categories = LoadableDetachableModel.of(() -> categoryCatalog.findAllCategories());
        return filterField(Fields.select(
                "category",
                "Category",
                categories.map(all -> all.stream().map(Category::id).toList()),
                new LambdaChoiceRenderer<Long>(
                        id -> categories.getObject().stream()
                                .filter(category -> category.id().equals(id))
                                .map(category -> category.active() ? category.name() : category.name() + " (inactive)")
                                .findFirst()
                                .orElse("#" + id),
                        String::valueOf),
                "All categories"));
    }

    /** "Unassigned", then every staff member, an inactive one labelled so. */
    private Component assignee() {
        IModel<List<StaffDto>> staff = LoadableDetachableModel.of(() -> staffAPI.findStaffMembers());
        return filterField(Fields.select(
                "assignee",
                "Assignee",
                staff.map(all -> {
                    var keys = new ArrayList<String>();
                    keys.add(UNASSIGNED);
                    all.forEach(member -> keys.add(String.valueOf(member.id())));
                    return keys;
                }),
                new LambdaChoiceRenderer<String>(
                        key -> UNASSIGNED.equals(key)
                                ? "Unassigned"
                                : staff.getObject().stream()
                                        .filter(member ->
                                                String.valueOf(member.id()).equals(key))
                                        .map(member -> member.active() ? member.name() : member.name() + " (inactive)")
                                        .findFirst()
                                        .orElse("#" + key),
                        key -> key),
                "All assignees"));
    }

    private static <T> Component filterField(SwDropdownChoice<T> field) {
        field.getInput().setNullValid(true);
        return field.setSize(SelectBehavior.Size.SMALL).setOrientation(BaseSwField.Orientation.HORIZONTAL);
    }

    private Component apply() {
        return new Button("apply").add(Sw.Behaviors.button().setSize(ButtonBehavior.Size.SMALL));
    }

    private Component clear() {
        return new BookmarkablePageLink<Void>("clear", AllTicketsPage.class)
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.GHOST).setSize(ButtonBehavior.Size.SMALL))
                .setVisible(filter.isActive());
    }

    private Component newTicket() {
        return new NewTicketButton("newTicket");
    }

    private Component tickets() {
        return new TicketTable(
                        "tickets",
                        getPageParameters(),
                        pageable -> ticketService.findAllTickets(filter, pageable),
                        "No tickets match these filters.",
                        TicketTable.Column.RAISED_BY,
                        TicketTable.Column.ASSIGNED_TO)
                .add(new VisibleWhen(anyTickets));
    }

    /** The filters in the address; a value the list doesn't know is ignored. */
    private static TicketFilter filterIn(PageParameters parameters) {
        return TicketFilter.parse(
                parameters.get("status").toOptionalString(),
                parameters.get("priority").toOptionalString(),
                parameters.get("category").toOptionalString(),
                parameters.get("assignee").toOptionalString());
    }

    /** What the filter form edits, named like the address's parameters. */
    static class Filters implements Serializable {
        @Nullable
        TicketStatus status;

        @Nullable
        TicketPriority priority;

        @Nullable
        Long category;

        @Nullable
        String assignee;

        static Filters of(TicketFilter filter) {
            var filters = new Filters();
            filters.status = filter.status();
            filters.priority = filter.priority();
            filters.category = filter.categoryId();
            filters.assignee = filter.unassigned()
                    ? UNASSIGNED
                    : filter.assigneeId() == null ? null : String.valueOf(filter.assigneeId());
            return filters;
        }

        PageParameters addTo(PageParameters parameters) {
            if (status != null) parameters.set("status", status.name());
            if (priority != null) parameters.set("priority", priority.name());
            if (category != null) parameters.set("category", category);
            if (assignee != null) parameters.set("assignee", assignee);
            return parameters;
        }
    }
}
