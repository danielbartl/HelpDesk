package dev.sivalabs.helpdesk.categories.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.jbaby.shadwick.components.form.SwTextArea;
import dev.jbaby.shadwick.components.form.SwTextField;
import dev.sivalabs.helpdesk.categories.control.CategoryNameAlreadyExistsException;
import dev.sivalabs.helpdesk.categories.control.CategoryService;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import java.util.List;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.http.flow.AbortWithHttpErrorCodeException;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.string.StringValueConversionException;
import org.apache.wicket.validation.validator.StringValidator;
import org.jspecify.annotations.Nullable;

/** `add-category` without an {@code id} parameter, `update-category` with one; for ADMIN. */
public class CategoryFormPage extends HelpDeskPage {
    private static final int NOT_FOUND = 404;

    @SpringBean
    private CategoryService categoryService;

    private final @Nullable Long categoryId;
    private final IModel<String> name = Model.of("");
    private final IModel<String> description = Model.of("");
    private SwTextField<String> nameField;

    public CategoryFormPage(PageParameters parameters) {
        super(parameters);
        categoryId = idOf(parameters);
        if (categoryId != null) {
            load(categoryId);
        }
    }

    private static @Nullable Long idOf(PageParameters parameters) {
        var id = parameters.get("id");
        if (id.isEmpty()) {
            return null;
        }
        try {
            return id.toLong();
        } catch (StringValueConversionException e) {
            throw new AbortWithHttpErrorCodeException(NOT_FOUND);
        }
    }

    private void load(Long id) {
        try {
            var category = categoryService.getCategory(id);
            name.setObject(category.name());
            description.setObject(category.description());
        } catch (ResourceNotFoundException e) {
            throw new AbortWithHttpErrorCodeException(NOT_FOUND);
        }
    }

    private boolean isNew() {
        return categoryId == null;
    }

    @Override
    protected String title() {
        return isNew() ? "Add Category" : "Edit Category";
    }

    @Override
    protected String navigationPath() {
        return "/admin/categories";
    }

    @Override
    protected List<Crumb> breadcrumb() {
        return List.of(Crumb.HOME, new Crumb("Categories", "/admin/categories"));
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        var card = new SwCard("card");
        card.add(form());
        add(card);
    }

    private Form<Void> form() {
        var form = new Form<Void>("form") {
            @Override
            protected void onSubmit() {
                save();
            }
        };
        nameField = nameField();
        form.add(new SwFormErrors("errors", form), nameField, descriptionField(), cancelLink(), saveButton());
        return form;
    }

    private SwTextField<String> nameField() {
        var field = new SwTextField<>("name", "Name", name);
        field.setRequired(true);
        field.addValidator(StringValidator.maximumLength(CategoryService.MAX_NAME_LENGTH));
        field.addToInput(AttributeModifier.replace("autocomplete", "off"));
        return field;
    }

    private SwTextArea<String> descriptionField() {
        var field = new SwTextArea<>("description", "Description", description);
        field.addValidator(StringValidator.maximumLength(CategoryService.MAX_DESCRIPTION_LENGTH));
        field.addToInput(AttributeModifier.replace("rows", "3"));
        return field;
    }

    private BookmarkablePageLink<Void> cancelLink() {
        var link = new BookmarkablePageLink<Void>("cancel", CategoriesPage.class);
        link.add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE));
        return link;
    }

    private Button saveButton() {
        var button = new Button("save");
        button.add(Sw.Behaviors.button());
        button.add(new Label("saveLabel", isNew() ? "Create Category" : "Save Changes"));
        return button;
    }

    private void save() {
        try {
            if (categoryId == null) {
                categoryService.createCategory(name.getObject(), description.getObject());
                getSession().success("Category created successfully");
            } else {
                categoryService.updateCategory(categoryId, name.getObject(), description.getObject());
                getSession().success("Category updated successfully");
            }
            setResponsePage(CategoriesPage.class);
        } catch (CategoryNameAlreadyExistsException e) {
            nameField.getInput().error("A category with this name already exists");
        }
    }
}
