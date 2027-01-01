package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.jbaby.shadwick.components.SwSubmitButton;
import dev.jbaby.shadwick.components.form.SwFileDropzone;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.tickets.control.CreateTicketCmd;
import dev.sivalabs.helpdesk.tickets.control.ImageUpload;
import dev.sivalabs.helpdesk.tickets.control.InvalidAttachmentException;
import dev.sivalabs.helpdesk.tickets.control.InvalidTicketCategoryException;
import dev.sivalabs.helpdesk.tickets.control.TicketImages;
import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import dev.sivalabs.helpdesk.users.control.AccessPolicy;
import dev.sivalabs.helpdesk.users.control.AuthUtils;
import jakarta.validation.ConstraintViolationException;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.form.upload.FileUpload;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.lang.Bytes;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;

/**
 * `create-ticket`, for residents and ADMIN. The fields are named like {@link CreateTicketCmd}'s components; the rules
 * are the command's, and a rejected command shows its violations next to the fields.
 */
public class NewTicketPage extends HelpDeskPage {
    private static final String IMAGE_TYPES = "image/png,image/jpeg,image/gif,image/webp";

    @SpringBean
    private Tickets tickets;

    @SpringBean
    private CategoryCatalog categoryCatalog;

    @SpringBean
    private AccessPolicy accessPolicy;

    private IModel<NewTicket> ticket;

    public NewTicketPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "New Ticket";
    }

    @Override
    protected String navigationPath() {
        return "/tickets/new";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        if (!accessPolicy.canCreateTicket(principal())) {
            throw new AccessDeniedException("Only administrators and residents can create tickets");
        }
        ticket = new CompoundPropertyModel<>(new NewTicket());
        add(card(form(titleField(), category(), priority(), description(), images(), cancel(), save())));
    }

    private Component card(Component form) {
        return new SwCard("card").add(form);
    }

    /** Multipart for the images; a request over the size of 3 full images and the text is refused whole. */
    private Component form(Component... fields) {
        var form = new Form<>("form", ticket) {
            @Override
            protected void onSubmit() {
                save(this);
            }
        };
        form.setMultiPart(true);
        form.setMaxSize(Bytes.bytes(TicketImages.MAX_IMAGES * TicketImages.MAX_BYTES
                + Bytes.megabytes(1).bytes()));
        return form.add(new SwFormErrors("errors", form)).add(fields);
    }

    /** The field {@code title}: {@code title()} is the page's own heading. */
    private Component titleField() {
        return Fields.text("title", "Title").setPlaceholder("e.g. Kitchen sink leaking");
    }

    /** The active categories: only those take new tickets. */
    private Component category() {
        IModel<List<Category>> categories = LoadableDetachableModel.of(() -> categoryCatalog.findActiveCategories());
        return Fields.select(
                "categoryId",
                "Category",
                categories.map(active -> active.stream().map(Category::id).toList()),
                new LambdaChoiceRenderer<Long>(
                        id -> categories.getObject().stream()
                                .filter(category -> category.id().equals(id))
                                .map(Category::name)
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
        return Fields.textArea("description", "Description")
                .addToInput(AttributeModifier.replace("rows", "5"))
                .setPlaceholder("Describe the issue and where it is (block, flat, floor).");
    }

    /** The browser checks the count, size and type as images are picked; the component checks the content (R2). */
    private Component images() {
        return new SwFileDropzone("images", "Images")
                .setAccept(IMAGE_TYPES)
                .setMaxFiles(TicketImages.MAX_IMAGES)
                .setMaxFileSize(Bytes.bytes(TicketImages.MAX_BYTES))
                .setLayout(SwFileDropzone.Layout.GRID)
                .setPreviews(true)
                .setDescription("Up to 3 images (PNG, JPG, GIF or WebP), 5 MB each. Optional.");
    }

    private Component cancel() {
        return new CancelLink("cancel", TicketList.of(accessPolicy, principal()).page());
    }

    /** Creates one ticket however often it is clicked: it ignores further clicks while its request is running (R1.8). */
    private Component save() {
        return new SwSubmitButton("save");
    }

    private void save(Form<?> form) {
        try {
            var id = tickets.createTicket(ticket.getObject().toCommand(AuthUtils.getCurrentUserIdOrThrow()));
            getSession().success("Ticket #" + id + " created successfully");
            setResponsePage(TicketList.of(accessPolicy, principal()).page());
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
        } catch (InvalidTicketCategoryException e) {
            FieldErrors.show(form, "categoryId", "Choose an active category");
        } catch (InvalidAttachmentException e) {
            FieldErrors.show(form, "images", e.getMessage());
        }
    }

    /** What the form edits: the command's components, mutable. */
    static class NewTicket implements Serializable {
        @Nullable
        String title;

        @Nullable
        Long categoryId;

        @Nullable
        TicketPriority priority = TicketPriority.MEDIUM;

        @Nullable
        String description;

        /** The files of this request only: Wicket closes them when the request ends. */
        transient @Nullable List<FileUpload> images;

        CreateTicketCmd toCommand(Long createdBy) {
            var uploads = images == null
                    ? List.<ImageUpload>of()
                    : images.stream()
                            .map(upload -> new ImageUpload(upload.getClientFileName(), upload.getBytes()))
                            .toList();
            return new CreateTicketCmd(title, description, priority, categoryId, createdBy, uploads);
        }
    }
}
