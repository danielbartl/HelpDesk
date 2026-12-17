package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
import dev.sivalabs.helpdesk.tickets.control.InvalidTicketCategoryException;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.control.UpdateTicketCmd;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import jakarta.validation.ConstraintViolationException;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;

/**
 * `update-ticket`, for ADMIN. The fields are named like {@link UpdateTicketCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class EditTicketPage extends HelpDeskPage {

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private CategoryCatalog categoryCatalog;

    @SpringBean
    private AccessPolicy accessPolicy;

    private IModel<Changes> changes;

    public EditTicketPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Edit Ticket #" + idParameter();
    }

    @Override
    protected String navigationPath() {
        return "/tickets";
    }

    @Override
    protected List<Crumb> breadcrumb() {
        return List.of(
                Crumb.HOME, TicketList.ALL.crumb(), new Crumb("Ticket #" + idParameter(), "/tickets/" + idParameter()));
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        if (!accessPolicy.canUpdateTicketDetails(principal())) {
            throw new AccessDeniedException("Only administrators can edit tickets");
        }
        var ticket = ticketService.getTicket(idParameter(), principal());
        changes = new CompoundPropertyModel<>(new Changes(ticket));
        add(card(form(titleField(), category(ticket.categoryId()), priority(), description(), cancel(), save())));
    }

    private Component card(Component form) {
        return new SwCard("card").add(form);
    }

    private Component form(Component... fields) {
        var form = new Form<>("form", changes) {
            @Override
            protected void onSubmit() {
                save(this);
            }
        };
        return form.add(new SwFormErrors("errors", form)).add(fields);
    }

    /** The field {@code title}: {@code title()} is the page's own heading. */
    private Component titleField() {
        return Fields.text("title", "Title");
    }

    /**
     * The active categories, and first the ticket's own if it was deactivated since, labelled so: the ticket may
     * keep it (R7.2).
     */
    private Component category(Long current) {
        IModel<List<Category>> categories =
                LoadableDetachableModel.of(() -> categoryCatalog.findAllCategories().stream()
                        .filter(category -> category.active() || category.id().equals(current))
                        .sorted((a, b) -> Boolean.compare(a.active(), b.active()))
                        .toList());
        return Fields.select(
                "categoryId",
                "Category",
                categories.map(offered -> offered.stream().map(Category::id).toList()),
                new LambdaChoiceRenderer<Long>(
                        id -> categories.getObject().stream()
                                .filter(category -> category.id().equals(id))
                                .map(category -> category.active() ? category.name() : category.name() + " (inactive)")
                                .findFirst()
                                .orElse("#" + id),
                        String::valueOf),
                "Select a category");
    }

    private Component priority() {
        return Fields.select(
                "priority",
                "Priority",
                Model.ofList(List.of(TicketPriority.values())),
                new LambdaChoiceRenderer<>(TicketPriority::getLabel, TicketPriority::name),
                "Select a priority");
    }

    private Component description() {
        return Fields.textArea("description", "Description").addToInput(AttributeModifier.replace("rows", "5"));
    }

    private Component cancel() {
        return new CancelLink("cancel", TicketPage.class, TicketPage.parametersFor(idParameter()));
    }

    private Component save() {
        return new SaveButton("save");
    }

    private void save(Form<?> form) {
        try {
            ticketService.updateTicket(changes.getObject().toCommand());
            getSession().success("Ticket #" + idParameter() + " updated successfully");
            setResponsePage(TicketPage.class, TicketPage.parametersFor(idParameter()));
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
        } catch (InvalidTicketCategoryException e) {
            FieldErrors.show(form, "categoryId", "Choose an active category");
        }
    }

    /** What the form edits: the command's components, mutable. */
    static class Changes implements Serializable {
        Long id;

        @Nullable
        String title;

        @Nullable
        Long categoryId;

        @Nullable
        TicketPriority priority;

        @Nullable
        String description;

        Changes(TicketDetails ticket) {
            id = ticket.id();
            title = ticket.title();
            categoryId = ticket.categoryId();
            priority = ticket.priority();
            description = ticket.description();
        }

        UpdateTicketCmd toCommand() {
            return new UpdateTicketCmd(id, title, description, priority, categoryId);
        }
    }
}
