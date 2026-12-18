package dev.sivalabs.helpdesk.categories.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the categories pages live. */
@Component
class CategoryMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/admin/categories", CategoriesPage.class);
        application.mountPage("/admin/categories/new", CategoryFormPage.class);
        application.mountPage("/admin/categories/${id}/edit", CategoryFormPage.class);
    }
}
