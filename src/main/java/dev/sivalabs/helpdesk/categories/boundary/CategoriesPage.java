package dev.sivalabs.helpdesk.categories.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.categories.control.CategoryService;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.shell.boundary.ActiveBadge;
import dev.sivalabs.helpdesk.shell.boundary.AddLink;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.ToggleActiveForm;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** `list-categories`, `deactivate-category` and `activate-category`, for ADMIN. */
public class CategoriesPage extends HelpDeskPage {

    @SpringBean
    private CategoryService categoryService;

    private IModel<List<Category>> categories;

    public CategoriesPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Categories";
    }

    @Override
    protected String navigationPath() {
        return "/admin/categories";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        categories = LoadableDetachableModel.of(() -> categoryService.findAllCategories());
        add(addLink(), table(rows()), empty());
    }

    private Component addLink() {
        return new AddLink("add", CategoryFormPage.class);
    }

    private Component table(Component rows) {
        return new SwTable("table").add(rows).add(new VisibleWhen(categories.map(list -> !list.isEmpty())));
    }

    private Component rows() {
        return new ListView<>("rows", categories) {
            @Override
            protected void populateItem(ListItem<Category> row) {
                var category = row.getModelObject();
                row.add(name(category), description(category), status(category), edit(category), toggle(category));
            }
        };
    }

    private Component name(Category category) {
        return new Label("name", category.name());
    }

    private Component description(Category category) {
        return new Label("description", category.description());
    }

    private Component status(Category category) {
        return new ActiveBadge("status", category.active());
    }

    private Component edit(Category category) {
        return new BookmarkablePageLink<Void>(
                        "edit", CategoryFormPage.class, new PageParameters().set("id", category.id()))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL));
    }

    private Component toggle(Category category) {
        return new ToggleActiveForm("toggle", category.active(), () -> {
            categoryService.setActive(category.id(), !category.active());
            getSession().success(category.active() ? "Category deactivated" : "Category activated");
            setResponsePage(CategoriesPage.class);
        });
    }

    private Component empty() {
        return new SwEmptyState("empty", "No categories yet")
                .setIcon("tags")
                .setHeadingLevel(2)
                .add(new VisibleWhen(categories.map(List::isEmpty)));
    }
}
