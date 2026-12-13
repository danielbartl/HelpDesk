package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.jbaby.shadwick.components.form.SwTelField;
import dev.jbaby.shadwick.components.form.SwTextArea;
import dev.jbaby.shadwick.components.form.SwTextField;
import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.control.ResidentService;
import dev.sivalabs.helpdesk.shell.boundary.CommandFields;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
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
 * `add-resident`, for ADMIN. The fields are named like {@link CreateResidentCmd}'s components; the rules are the
 * command's, and a rejected command shows its violations next to the fields.
 */
public class AddResidentPage extends HelpDeskPage {

    @SpringBean
    private ResidentService residentService;

    private final NewResident resident = new NewResident();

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
        var card = new SwCard("card");
        card.add(form());
        add(card);
    }

    private Form<NewResident> form() {
        var form = new Form<>("form", new CompoundPropertyModel<>(resident)) {
            @Override
            protected void onSubmit() {
                save(this);
            }
        };
        form.add(new SwFormErrors("errors", form));
        form.add(new SwTextField<String>("name", "Name").addToInput(AttributeModifier.replace("autocomplete", "off")));
        form.add(CommandFields.email("email", "Email"));
        form.add(CommandFields.newPassword("password", "Initial password"));
        form.add(new SwTextField<String>("flatNumber", "Flat number")
                .setPlaceholder("e.g. A-101")
                .addToInput(AttributeModifier.replace("autocomplete", "off")));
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
        var link = new BookmarkablePageLink<Void>("cancel", ResidentsPage.class);
        link.add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE));
        return link;
    }

    private Button saveButton() {
        var button = new Button("save");
        button.add(Sw.Behaviors.button());
        return button;
    }

    private void save(Form<NewResident> form) {
        try {
            residentService.createResident(resident.toCommand());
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
        String name;
        String email;
        String password;
        String flatNumber;
        String mobile;
        String permanentAddress;

        CreateResidentCmd toCommand() {
            return new CreateResidentCmd(name, email, password, flatNumber, mobile, permanentAddress);
        }
    }
}
