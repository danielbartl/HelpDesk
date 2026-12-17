package dev.sivalabs.helpdesk.categories.boundary;

import dev.sivalabs.helpdesk.shell.boundary.PageMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the categories pages live. */
@Component
class CategoryPageMounts implements PageMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/admin/categories", CategoriesPage.class);
        application.mountPage("/admin/categories/new", CategoryFormPage.class);
        application.mountPage("/admin/categories/${id}/edit", CategoryFormPage.class);
    }
}
