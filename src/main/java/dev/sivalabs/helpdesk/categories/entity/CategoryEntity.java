package dev.sivalabs.helpdesk.categories.entity;

import dev.sivalabs.helpdesk.shared.BaseEntity;
import jakarta.persistence.*;
import org.jspecify.annotations.Nullable;

/** One category. It keeps its own rules on names and descriptions; uniqueness needs the others, so control checks it. */
@Entity
@Table(name = "categories")
public class CategoryEntity extends BaseEntity {
    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "category_id_generator")
    @SequenceGenerator(name = "category_id_generator", sequenceName = "category_id_seq", allocationSize = 50)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private String description;

    @Column(nullable = false)
    private boolean active = true;

    protected CategoryEntity() {}

    /** A new, active category; the name and description are checked and trimmed. */
    public static CategoryEntity named(String name, @Nullable String description) {
        var category = new CategoryEntity();
        category.rename(name, description);
        return category;
    }

    public void rename(String name, @Nullable String description) {
        this.name = validName(name);
        this.description = validDescription(description);
    }

    /**
     * The name as a category stores it: trimmed, not blank, at most {@link #MAX_NAME_LENGTH} characters. Control
     * checks a name with it before comparing it with the others', so that a rejected name never reaches the database.
     */
    public static String validName(@Nullable String name) {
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

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
