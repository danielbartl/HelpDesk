package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.sivalabs.helpdesk.residents.control.UpdateResidentCmd;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
import dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException;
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
 * `update-resident`, for ADMIN. The fields are named like {@link UpdateResidentCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class EditResidentPage extends HelpDeskPage {

    @SpringBean
    private Residents residents;

    private IModel<Changes> changes;

    public EditResidentPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Edit Resident";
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
        changes = new CompoundPropertyModel<>(new Changes(residents.getResident(idParameter())));
        add(card(form(name(), email(), flatNumber(), mobile(), permanentAddress(), cancel(), save())));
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
            residents.updateResident(changes.getObject().toCommand());
            getSession().success("Resident updated successfully");
            setResponsePage(ResidentsPage.class);
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
        } catch (EmailAlreadyExistsException e) {
            FieldErrors.show(form, "email", "A user with this email already exists");
        }
    }

    /** What the form edits: the command's components, mutable. */
    static class Changes implements Serializable {
        Long id;

        @Nullable
        String name;

        @Nullable
        String email;

        @Nullable
        String flatNumber;

        @Nullable
        String mobile;

        @Nullable
        String permanentAddress;

        Changes(Resident resident) {
            id = resident.id();
            name = resident.name();
            email = resident.email();
            flatNumber = resident.flatNumber();
            mobile = resident.mobile();
            permanentAddress = resident.permanentAddress();
        }

        UpdateResidentCmd toCommand() {
            return new UpdateResidentCmd(id, name, email, flatNumber, mobile, permanentAddress);
        }
    }
}
