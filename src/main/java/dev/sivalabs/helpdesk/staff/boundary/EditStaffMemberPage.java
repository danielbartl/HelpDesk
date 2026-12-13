package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.jbaby.shadwick.components.form.SwMultiCombobox;
import dev.sivalabs.helpdesk.categories.boundary.CategoryAPI;
import dev.sivalabs.helpdesk.categories.boundary.CategoryDto;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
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
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.http.flow.AbortWithHttpErrorCodeException;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.string.StringValueConversionException;
import org.jspecify.annotations.Nullable;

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

    private IModel<Changes> changes;

    private IModel<List<CategoryDto>> offeredCategories;

    public EditStaffMemberPage(PageParameters parameters) {
        super(parameters);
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

    @Override
    protected void onInitialize() {
        super.onInitialize();
        var member = load(staffMemberId());
        changes = new CompoundPropertyModel<>(new Changes(member));
        offeredCategories = offeredTo(List.copyOf(member.categoryIds()));
        add(card(form(name(), email(), mobile(), permanentAddress(), categories(), cancel(), save())));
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

    private Component name() {
        return Fields.text("name", "Name");
    }

    private Component email() {
        return Fields.email("email", "Email");
    }

    private Component mobile() {
        return Fields.tel("mobile", "Mobile").setPlaceholder("e.g. 9876543210");
    }

    private Component permanentAddress() {
        return Fields.textArea("permanentAddress", "Permanent address").setDescription("Optional.");
    }

    /** The categories offered, by id; an inactive one is labelled so, and an id not offered is rejected. */
    private Component categories() {
        return new SwMultiCombobox<Long>(
                        "categoryIds",
                        offeredCategories.map(categories ->
                                categories.stream().map(CategoryDto::id).toList()))
                .setChoiceId(String::valueOf)
                .setDisplay(this::categoryLabel)
                .setPlaceholder("Add a category")
                .setEmpty("No categories found.")
                .setAutoHighlight(true)
                .setDescription("Tickets in these categories can be assigned to this staff member.")
                .setLabel("Categories");
    }

    private Component cancel() {
        return new CancelLink("cancel", StaffPage.class);
    }

    private Component save() {
        return new SaveButton("save");
    }

    private void save(Form<?> form) {
        try {
            staffService.updateStaffMember(changes.getObject().toCommand());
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

    /** The id of the staff member to edit; an id that isn't a number is not found. */
    private long staffMemberId() {
        try {
            return getPageParameters().get("id").toLong();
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

    /**
     * Active categories, and the inactive ones the staff member handled when the page opened, so that saving other
     * changes doesn't drop them (R3.4).
     */
    private IModel<List<CategoryDto>> offeredTo(List<Long> handled) {
        return LoadableDetachableModel.of(() -> categoryAPI.findAllCategories().stream()
                .filter(category -> category.active() || handled.contains(category.id()))
                .toList());
    }

    private String categoryLabel(Long id) {
        return offeredCategories.getObject().stream()
                .filter(category -> category.id().equals(id))
                .findFirst()
                .map(category -> category.active() ? category.name() : category.name() + " (inactive)")
                .orElse("#" + id);
    }

    /** What the form edits: the command's components, mutable. */
    static class Changes implements Serializable {
        Long id;

        @Nullable
        String name;

        @Nullable
        String email;

        @Nullable
        String mobile;

        @Nullable
        String permanentAddress;

        List<Long> categoryIds;

        Changes(StaffMember member) {
            id = member.id();
            name = member.name();
            email = member.email();
            mobile = member.mobile();
            permanentAddress = member.permanentAddress();
            categoryIds = new ArrayList<>(member.categoryIds());
        }

        UpdateStaffCmd toCommand() {
            return new UpdateStaffCmd(id, name, email, mobile, permanentAddress, new LinkedHashSet<>(categoryIds));
        }
    }
}
