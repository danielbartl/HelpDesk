package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.control.ResidentService;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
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
 * `add-resident`, for ADMIN. The fields are named like {@link CreateResidentCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class AddResidentPage extends HelpDeskPage {

    @SpringBean
    private ResidentService residentService;

    private IModel<NewResident> resident;

    public AddResidentPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Add Resident";
    }

    @Override
    protected String navigationPath() {
        return "/admin/residents";
    }

    @Override
    protected List<Crumb> breadcrumb() {
        return List.of(Crumb.HOME, new Crumb("Residents", "/admin/residents"));
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        resident = new CompoundPropertyModel<>(new NewResident());
        add(card(form(
                name(), email(), initialPassword(), flatNumber(), mobile(), permanentAddress(), cancel(), save())));
    }

    private Component card(Component form) {
        return new SwCard("card").add(form);
    }

    private Component form(Component... fields) {
        var form = new Form<>("form", resident) {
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

    private Component flatNumber() {
        return Fields.text("flatNumber", "Flat number").setPlaceholder("e.g. A-101");
    }

    private Component mobile() {
        return Fields.tel("mobile", "Mobile").setPlaceholder("e.g. 9876543210");
    }

    private Component permanentAddress() {
        return Fields.textArea("permanentAddress", "Permanent address").setDescription("Optional.");
    }

    private Component cancel() {
        return new CancelLink("cancel", ResidentsPage.class);
    }

    private Component save() {
        return new SaveButton("save");
    }

    private void save(Form<?> form) {
        try {
            residentService.createResident(resident.getObject().toCommand());
            getSession().success("Resident created successfully");
            setResponsePage(ResidentsPage.class);
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
        } catch (EmailAlreadyExistsException e) {
            FieldErrors.show(form, "email", "A user with this email already exists");
        }
    }

    /** What the form edits: the command's components, mutable. */
    static class NewResident implements Serializable {
        @Nullable
        String name;

        @Nullable
        String email;

        @Nullable
        String password;

        @Nullable
        String flatNumber;

        @Nullable
        String mobile;

        @Nullable
        String permanentAddress;

        CreateResidentCmd toCommand() {
            return new CreateResidentCmd(name, email, password, flatNumber, mobile, permanentAddress);
        }
    }
}
