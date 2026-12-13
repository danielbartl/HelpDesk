package dev.sivalabs.helpdesk.categories.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwIcon;
import dev.jbaby.shadwick.components.SwTable;
import dev.sivalabs.helpdesk.categories.control.CategoryService;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import java.util.List;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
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

    private final IModel<List<Category>> categories =
            LoadableDetachableModel.of(() -> categoryService.findAllCategories());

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
        add(addLink(), table(), empty());
    }

    private BookmarkablePageLink<Void> addLink() {
        var link = new BookmarkablePageLink<Void>("add", CategoryFormPage.class);
        link.add(Sw.Behaviors.button());
        link.add(new SwIcon("icon", "plus"));
        return link;
    }

    private SwTable table() {
        var table = new SwTable("table") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(!categories.getObject().isEmpty());
            }
        };
        table.add(new ListView<>("rows", categories) {
            @Override
            protected void populateItem(ListItem<Category> item) {
                populateRow(item, item.getModelObject());
            }
        });
        return table;
    }

    private void populateRow(ListItem<Category> item, Category category) {
        item.add(new Label("name", category.name()));
        item.add(new Label("description", category.description()));
        item.add(
                category.active()
                        ? new SwBadge("status", "Active", BadgeBehavior.Variant.SECONDARY)
                        : new SwBadge("status", "Inactive", BadgeBehavior.Variant.OUTLINE));
        item.add(new BookmarkablePageLink<Void>(
                        "edit", CategoryFormPage.class, new PageParameters().set("id", category.id()))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL)));
        item.add(toggleForm(category));
    }

    private Form<Void> toggleForm(Category category) {
        var form = new Form<Void>("toggle");
        var button = new Button("toggleButton") {
            @Override
            public void onSubmit() {
                toggle(category);
            }
        };
        button.add(Sw.Behaviors.button(
                        category.active() ? ButtonBehavior.Variant.DESTRUCTIVE : ButtonBehavior.Variant.SECONDARY)
                .setSize(ButtonBehavior.Size.SMALL));
        button.add(new Label("toggleLabel", category.active() ? "Deactivate" : "Activate"));
        form.add(button);
        return form;
    }

    private void toggle(Category category) {
        categoryService.setActive(category.id(), !category.active());
        getSession().success(category.active() ? "Category deactivated" : "Category activated");
        setResponsePage(CategoriesPage.class);
    }

    private SwEmptyState empty() {
        var empty = new SwEmptyState("empty", "No categories yet") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(categories.getObject().isEmpty());
            }
        };
        empty.setIcon("tags").setHeadingLevel(2);
        return empty;
    }

    @Override
    protected void onDetach() {
        categories.detach();
        super.onDetach();
    }
}
