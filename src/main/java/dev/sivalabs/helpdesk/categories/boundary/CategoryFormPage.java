package dev.sivalabs.helpdesk.categories.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwFormErrors;
import dev.sivalabs.helpdesk.categories.control.CategoryNameAlreadyExistsException;
import dev.sivalabs.helpdesk.categories.control.CategoryService;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import dev.sivalabs.helpdesk.shell.boundary.CancelLink;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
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

    private IModel<CategoryDetails> details;

    public CategoryFormPage(PageParameters parameters) {
        super(parameters);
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
        details = new CompoundPropertyModel<>(isNew() ? new CategoryDetails() : load(categoryId()));
        add(card(form(name(), description(), cancel(), save())));
    }

    private Component card(Component form) {
        return new SwCard("card").add(form);
    }

    private Component form(Component... fields) {
        var form = new Form<>("form", details) {
            @Override
            protected void onSubmit() {
                save(this);
            }
        };
        return form.add(new SwFormErrors("errors", form)).add(fields);
    }

    private Component name() {
        return Fields.text("name", "Name")
                .setRequired(true)
                .addValidator(StringValidator.maximumLength(CategoryService.MAX_NAME_LENGTH));
    }

    private Component description() {
        return Fields.textArea("description", "Description")
                .addValidator(StringValidator.maximumLength(CategoryService.MAX_DESCRIPTION_LENGTH));
    }

    private Component cancel() {
        return new CancelLink("cancel", CategoriesPage.class);
    }

    private Component save() {
        return new SaveButton("save").add(new Label("saveLabel", isNew() ? "Create Category" : "Save Changes"));
    }

    private void save(Form<?> form) {
        var category = details.getObject();
        try {
            if (isNew()) {
                categoryService.createCategory(category.name, category.description);
                getSession().success("Category created successfully");
            } else {
                categoryService.updateCategory(categoryId(), category.name, category.description);
                getSession().success("Category updated successfully");
            }
            setResponsePage(CategoriesPage.class);
        } catch (CategoryNameAlreadyExistsException e) {
            FieldErrors.show(form, "name", "A category with this name already exists");
        }
    }

    private boolean isNew() {
        return getPageParameters().get("id").isEmpty();
    }

    /** The id of the category to edit; an id that isn't a number is not found. */
    private long categoryId() {
        try {
            return getPageParameters().get("id").toLong();
        } catch (StringValueConversionException e) {
            throw new AbortWithHttpErrorCodeException(NOT_FOUND);
        }
    }

    private CategoryDetails load(long id) {
        try {
            var category = categoryService.getCategory(id);
            return new CategoryDetails(category.name(), category.description());
        } catch (ResourceNotFoundException e) {
            throw new AbortWithHttpErrorCodeException(NOT_FOUND);
        }
    }

    /** What the form edits. */
    static class CategoryDetails implements Serializable {
        @Nullable
        String name;

        @Nullable
        String description;

        CategoryDetails() {}

        CategoryDetails(String name, @Nullable String description) {
            this.name = name;
            this.description = description;
        }
    }
}
