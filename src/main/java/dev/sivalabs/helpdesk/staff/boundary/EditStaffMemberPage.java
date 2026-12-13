package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.jbaby.shadwick.components.form.SwMultiCombobox;
import dev.jbaby.shadwick.components.form.SwTelField;
import dev.jbaby.shadwick.components.form.SwTextArea;
import dev.jbaby.shadwick.components.form.SwTextField;
import dev.sivalabs.helpdesk.categories.boundary.CategoryAPI;
import dev.sivalabs.helpdesk.categories.boundary.CategoryDto;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import dev.sivalabs.helpdesk.shell.boundary.CommandFields;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.staff.control.InvalidCategoryException;
import dev.sivalabs.helpdesk.staff.control.StaffService;
import dev.sivalabs.helpdesk.staff.control.UpdateStaffCmd;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import dev.sivalabs.helpdesk.users.EmailAlreadyExistsException;
import jakarta.validation.ConstraintViolationException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.http.flow.AbortWithHttpErrorCodeException;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.string.StringValueConversionException;

/**
 * `update-staff-member`, for ADMIN. The fields are named like {@link UpdateStaffCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class EditStaffMemberPage extends HelpDeskPage {
    private static final int NOT_FOUND = 404;

    @SpringBean
    private StaffService staffService;

    @SpringBean
    private CategoryAPI categoryAPI;

    private final Changes changes;

    /** The categories the staff member handles now, inactive ones included (R3.4). */
    private final List<Long> handledNow;

    private final IModel<List<CategoryDto>> offeredCategories = LoadableDetachableModel.of(this::findOfferedCategories);

    public EditStaffMemberPage(PageParameters parameters) {
        super(parameters);
        var member = load(idOf(parameters));
        changes = Changes.of(member);
        handledNow = List.copyOf(member.categoryIds());
    }

    @Override
    protected String title() {
        return "Edit Staff member";
    }

    @Override
    protected String navigationPath() {
        return "/admin/staff";
    }

    @Override
    protected List<Crumb> breadcrumb() {
        return List.of(Crumb.HOME, new Crumb("Staff", "/admin/staff"));
    }

    private static long idOf(PageParameters parameters) {
        try {
            return parameters.get("id").toLong();
        } catch (StringValueConversionException e) {
            throw new AbortWithHttpErrorCodeException(NOT_FOUND);
        }
    }

    private StaffMember load(long id) {
        try {
            return staffService.getStaffMember(id);
        } catch (ResourceNotFoundException e) {
            throw new AbortWithHttpErrorCodeException(NOT_FOUND);
        }
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        var card = new SwCard("card");
        card.add(form());
        add(card);
    }

    private Form<Changes> form() {
        var form = new Form<>("form", new CompoundPropertyModel<>(changes)) {
            @Override
            protected void onSubmit() {
                save(this);
            }
        };
        form.add(new SwFormErrors("errors", form));
        form.add(new SwTextField<String>("name", "Name").addToInput(AttributeModifier.replace("autocomplete", "off")));
        form.add(CommandFields.email("email", "Email"));
        form.add(new SwTelField("mobile", "Mobile")
                .setPlaceholder("e.g. 9876543210")
                .addToInput(AttributeModifier.replace("autocomplete", "off")));
        form.add(new SwTextArea<String>("permanentAddress", "Permanent address")
                .setDescription("Optional.")
                .addToInput(AttributeModifier.replace("rows", "3")));
        form.add(categories());
        form.add(cancelLink(), saveButton());
        return form;
    }

    private SwMultiCombobox<Long> categories() {
        IModel<List<Long>> ids = offeredCategories.map(
                categories -> categories.stream().map(CategoryDto::id).toList());
        return new SwMultiCombobox<Long>("categoryIds", ids)
                .setChoiceId(String::valueOf)
                .setDisplay(this::categoryLabel)
                .setPlaceholder("Add a category")
                .setEmpty("No categories found.")
                .setAutoHighlight(true)
                .setDescription("Tickets in these categories can be assigned to this staff member.")
                .setLabel("Categories");
    }

    /** Active categories, and the inactive ones the staff member already handles so that they are not dropped. */
    private List<CategoryDto> findOfferedCategories() {
        return categoryAPI.findAllCategories().stream()
                .filter(category -> category.active() || handledNow.contains(category.id()))
                .toList();
    }

    private String categoryLabel(Long id) {
        Map<Long, CategoryDto> byId =
                offeredCategories.getObject().stream().collect(Collectors.toMap(CategoryDto::id, c -> c));
        var category = byId.get(id);
        if (category == null) {
            return "#" + id;
        }
        return category.active() ? category.name() : category.name() + " (inactive)";
    }

    private BookmarkablePageLink<Void> cancelLink() {
        var link = new BookmarkablePageLink<Void>("cancel", StaffPage.class);
        link.add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE));
        return link;
    }

    private Button saveButton() {
        var button = new Button("save");
        button.add(Sw.Behaviors.button());
        return button;
    }

    private void save(Form<Changes> form) {
        try {
            staffService.updateStaffMember(changes.toCommand());
            getSession().success("Staff member updated successfully");
            setResponsePage(StaffPage.class);
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
        } catch (EmailAlreadyExistsException e) {
            FieldErrors.show(form, "email", "A user with this email already exists");
        } catch (InvalidCategoryException e) {
            FieldErrors.show(form, "categoryIds", "Choose only active categories");
        }
    }

    @Override
    protected void onDetach() {
        offeredCategories.detach();
        super.onDetach();
    }

    /** What the form edits: the command's components, mutable. */
    static class Changes implements Serializable {
        Long id;
        String name;
        String email;
        String mobile;
        String permanentAddress;
        List<Long> categoryIds = new ArrayList<>();

        static Changes of(StaffMember member) {
            var changes = new Changes();
            changes.id = member.id();
            changes.name = member.name();
            changes.email = member.email();
            changes.mobile = member.mobile();
            changes.permanentAddress = member.permanentAddress();
            changes.categoryIds = new ArrayList<>(member.categoryIds());
            return changes;
        }

        UpdateStaffCmd toCommand() {
            return new UpdateStaffCmd(id, name, email, mobile, permanentAddress, new LinkedHashSet<>(categoryIds));
        }
    }
}
