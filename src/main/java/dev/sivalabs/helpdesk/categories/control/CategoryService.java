package dev.sivalabs.helpdesk.categories.control;

import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.categories.entity.CategoryEntity;
import dev.sivalabs.helpdesk.categories.entity.CategoryRepository;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The slice's use cases. Reads are open to every caller; changes are for ADMIN only. */
@Service
public class CategoryService {
    private static final Logger LOG = LoggerFactory.getLogger(CategoryService.class);

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 500;

    private final CategoryRepository categoryRepository;

    CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<Category> findAllCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(Category::of)
                .toList();
    }

    /** Categories that new tickets may use and staff may be assigned to. */
    @Transactional(readOnly = true)
    public List<Category> findActiveCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(Category::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isActiveCategory(Long id) {
        return categoryRepository.existsByIdAndActiveTrue(id);
    }

    @Transactional(readOnly = true)
    public Category getCategory(Long id) {
        return Category.of(load(id));
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageCategories(principal)")
    public void createCategory(String name, @Nullable String description) {
        var trimmed = validName(name);
        if (categoryRepository.existsByNameIgnoreCase(trimmed)) {
            throw new CategoryNameAlreadyExistsException(trimmed);
        }
        var category = new CategoryEntity();
        category.setName(trimmed);
        category.setDescription(validDescription(description));
        categoryRepository.save(category);
        LOG.info("Category {} '{}' created", category.getId(), trimmed);
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageCategories(principal)")
    public void updateCategory(Long id, String name, @Nullable String description) {
        var category = load(id);
        var trimmed = validName(name);
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(trimmed, id)) {
            throw new CategoryNameAlreadyExistsException(trimmed);
        }
        category.setName(trimmed);
        category.setDescription(validDescription(description));
        LOG.info("Category {} updated, now named '{}'", id, trimmed);
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageCategories(principal)")
    public void setActive(Long id, boolean active) {
        load(id).setActive(active);
        LOG.info("Category {} {}", id, active ? "activated" : "deactivated");
    }

    private CategoryEntity load(Long id) {
        return categoryRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category " + id + " not found"));
    }

    private static String validName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A category needs a name");
        }
        var trimmed = name.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("A category name has at most " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    private static @Nullable String validDescription(@Nullable String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        var trimmed = description.trim();
        if (trimmed.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "A category description has at most " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        return trimmed;
    }
}
