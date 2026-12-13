package dev.sivalabs.helpdesk.categories.boundary;

import dev.sivalabs.helpdesk.categories.control.CategoryService;
import dev.sivalabs.helpdesk.categories.entity.Category;
import java.util.List;
import org.springframework.stereotype.Component;

/** The categories slice's direct-call API for other slices (`offer-categories`). */
@Component
public class CategoryAPI {
    private final CategoryService categoryService;

    CategoryAPI(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    public List<CategoryDto> findAllCategories() {
        return categoryService.findAllCategories().stream()
                .map(CategoryAPI::toDto)
                .toList();
    }

    public List<CategoryDto> findActiveCategories() {
        return categoryService.findActiveCategories().stream()
                .map(CategoryAPI::toDto)
                .toList();
    }

    /** Whether a category with this id exists and is active (new tickets may only use active categories). */
    public boolean isActiveCategory(Long id) {
        return categoryService.isActiveCategory(id);
    }

    private static CategoryDto toDto(Category c) {
        return new CategoryDto(c.id(), c.name(), c.description(), c.active());
    }
}
