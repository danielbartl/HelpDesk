package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.jbaby.shadwick.components.form.SwTelField;
import dev.jbaby.shadwick.components.form.SwTextArea;
import dev.jbaby.shadwick.components.form.SwTextField;
import dev.sivalabs.helpdesk.shell.boundary.CommandFields;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.staff.control.CreateStaffCmd;
import dev.sivalabs.helpdesk.staff.control.StaffService;
import dev.sivalabs.helpdesk.users.EmailAlreadyExistsException;
import jakarta.validation.ConstraintViolationException;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/**
 * `add-staff-member`, for ADMIN. The fields are named like {@link CreateStaffCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class AddStaffMemberPage extends HelpDeskPage {

    @SpringBean
    private StaffService staffService;

    private final NewStaffMember staffMember = new NewStaffMember();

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
        var card = new SwCard("card");
        card.add(form());
        add(card);
    }

    private Form<NewStaffMember> form() {
        var form = new Form<>("form", new CompoundPropertyModel<>(staffMember)) {
            @Override
            protected void onSubmit() {
                save(this);
            }
        };
        form.add(new SwFormErrors("errors", form));
        form.add(new SwTextField<String>("name", "Name").addToInput(AttributeModifier.replace("autocomplete", "off")));
        form.add(CommandFields.email("email", "Email"));
        form.add(CommandFields.newPassword("password", "Initial password"));
        form.add(new SwTelField("mobile", "Mobile")
                .setPlaceholder("e.g. 9876543210")
                .addToInput(AttributeModifier.replace("autocomplete", "off")));
        form.add(new SwTextArea<String>("permanentAddress", "Permanent address")
                .setDescription("Optional.")
                .addToInput(AttributeModifier.replace("rows", "3")));
        form.add(cancelLink(), saveButton());
        return form;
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

    private void save(Form<NewStaffMember> form) {
        try {
            staffService.createStaffMember(staffMember.toCommand());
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
        String name;
        String email;
        String password;
        String mobile;
        String permanentAddress;

        CreateStaffCmd toCommand() {
            return new CreateStaffCmd(name, email, password, mobile, permanentAddress);
        }
    }
}
