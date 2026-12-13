package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
import dev.sivalabs.helpdesk.staff.control.CreateStaffCmd;
import dev.sivalabs.helpdesk.staff.control.StaffService;
import dev.sivalabs.helpdesk.users.EmailAlreadyExistsException;
import jakarta.validation.ConstraintViolationException;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;

/**
 * `add-staff-member`, for ADMIN. The fields are named like {@link CreateStaffCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class AddStaffMemberPage extends HelpDeskPage {

    @SpringBean
    private StaffService staffService;

    private IModel<NewStaffMember> staffMember;

    public AddStaffMemberPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Add Staff member";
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
        staffMember = new CompoundPropertyModel<>(new NewStaffMember());
        add(card(form(name(), email(), initialPassword(), mobile(), permanentAddress(), cancel(), save())));
    }

    private Component card(Component form) {
        return new SwCard("card").add(form);
    }

    private Component form(Component... fields) {
        var form = new Form<>("form", staffMember) {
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

    private Component initialPassword() {
        return Fields.newPassword("password", "Initial password");
    }

    private Component mobile() {
        return Fields.tel("mobile", "Mobile").setPlaceholder("e.g. 9876543210");
    }

    private Component permanentAddress() {
        return Fields.textArea("permanentAddress", "Permanent address").setDescription("Optional.");
    }

    private Component cancel() {
        return new CancelLink("cancel", StaffPage.class);
    }

    private Component save() {
        return new SaveButton("save");
    }

    private void save(Form<?> form) {
        try {
            staffService.createStaffMember(staffMember.getObject().toCommand());
            getSession().success("Staff member created successfully");
            setResponsePage(StaffPage.class);
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
        } catch (EmailAlreadyExistsException e) {
            FieldErrors.show(form, "email", "A user with this email already exists");
        }
    }

    /** What the form edits: the command's components, mutable. */
    static class NewStaffMember implements Serializable {
        @Nullable
        String name;

        @Nullable
        String email;

        @Nullable
        String password;

        @Nullable
        String mobile;

        @Nullable
        String permanentAddress;

        CreateStaffCmd toCommand() {
            return new CreateStaffCmd(name, email, password, mobile, permanentAddress);
        }
    }
}
