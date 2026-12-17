package dev.sivalabs.helpdesk.categories.boundary;

import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.entity.Category;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The categories pages' entry point: each use case in its own transaction, changes for ADMIN only. */
@Component
public class Categories {
    private final CategoryCatalog catalog;

    Categories(CategoryCatalog catalog) {
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<Category> findAllCategories() {
        return catalog.findAllCategories();
    }

    @Transactional(readOnly = true)
    public Category category(Long id) {
        return catalog.category(id);
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageCategories(principal)")
    public void createCategory(String name, @Nullable String description) {
        catalog.createCategory(name, description);
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageCategories(principal)")
    public void updateCategory(Long id, String name, @Nullable String description) {
        catalog.updateCategory(id, name, description);
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageCategories(principal)")
    public void setActive(Long id, boolean active) {
        catalog.setActive(id, active);
    }
}
