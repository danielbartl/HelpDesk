package dev.sivalabs.helpdesk.categories.entity;

import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/** A category as the slice's control and pages see it, detached from persistence. */
public record Category(Long id, String name, @Nullable String description, boolean active) implements Serializable {

    public static Category of(CategoryEntity entity) {
        return new Category(entity.getId(), entity.getName(), entity.getDescription(), entity.isActive());
    }
}
