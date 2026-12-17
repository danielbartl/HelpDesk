package dev.sivalabs.helpdesk.categories.control;

import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.categories.entity.CategoryEntity;
import dev.sivalabs.helpdesk.categories.entity.CategoryRepository;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The maintenance categories, kept with unique names. The categories pages reach it through {@code Categories}, which
 * adds transactions and authorization; other components call it directly, within their own boundary's transaction.
 */
@Component
public class CategoryCatalog {
    private static final Logger LOG = LoggerFactory.getLogger(CategoryCatalog.class);

    private final CategoryRepository categoryRepository;

    CategoryCatalog(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> findAllCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(Category::of)
                .toList();
    }

    /** Categories that new tickets may use and staff may be assigned to. */
    public List<Category> findActiveCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(Category::of)
                .toList();
    }

    /** Whether a category with this id exists and is active (new tickets may only use active categories). */
    public boolean isActiveCategory(Long id) {
        return categoryRepository.existsByIdAndActiveTrue(id);
    }

    public Category category(Long id) {
        return Category.of(load(id));
    }

    public void createCategory(String name, @Nullable String description) {
        var unique = uniqueName(name, null);
        var category = categoryRepository.save(CategoryEntity.named(unique, description));
        LOG.info("Category {} '{}' created", category.getId(), unique);
    }

    public void updateCategory(Long id, String name, @Nullable String description) {
        var category = load(id);
        var unique = uniqueName(name, id);
        category.rename(unique, description);
        LOG.info("Category {} updated, now named '{}'", id, unique);
    }

    public void setActive(Long id, boolean active) {
        load(id).setActive(active);
        LOG.info("Category {} {}", id, active ? "activated" : "deactivated");
    }

    /** The valid name, if no other category than {@code id} has it, ignoring case. */
    private String uniqueName(String name, @Nullable Long id) {
        var valid = CategoryEntity.validName(name);
        var taken = id == null
                ? categoryRepository.existsByNameIgnoreCase(valid)
                : categoryRepository.existsByNameIgnoreCaseAndIdNot(valid, id);
        if (taken) {
            throw new CategoryNameAlreadyExistsException(valid);
        }
        return valid;
    }

    private CategoryEntity load(Long id) {
        return categoryRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category " + id + " not found"));
    }
}
