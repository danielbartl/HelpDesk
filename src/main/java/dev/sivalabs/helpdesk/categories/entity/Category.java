package dev.sivalabs.helpdesk.categories.entity;

import java.io.Serializable;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/** A category detached from persistence, as pages and other components see it. */
@NamedInterface("entity")
public record Category(Long id, String name, @Nullable String description, boolean active) implements Serializable {

    public static Category of(CategoryEntity entity) {
        return new Category(entity.getId(), entity.getName(), entity.getDescription(), entity.isActive());
    }
}
