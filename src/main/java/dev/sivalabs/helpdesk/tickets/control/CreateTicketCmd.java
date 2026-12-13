package dev.sivalabs.helpdesk.tickets.control;

import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * `create-ticket`: a ticket raised by {@code createdBy}, with up to {@value TicketImages#MAX_IMAGES} images. The images'
 * own rules are checked when the ticket is created ({@link TicketImages}).
 */
public record CreateTicketCmd(
        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        @Nullable
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 5000, message = "Description must be at most 5000 characters")
        @Nullable
        String description,

        @NotNull(message = "Priority is required") @Nullable TicketPriority priority,

        @NotNull(message = "Category is required") @Nullable Long categoryId,

        @NotNull Long createdBy,

        List<ImageUpload> images) {

    public CreateTicketCmd {
        images = images == null ? List.of() : List.copyOf(images);
    }

    public CreateTicketCmd(
            @Nullable String title,
            @Nullable String description,
            @Nullable TicketPriority priority,
            @Nullable Long categoryId,
            Long createdBy) {
        this(title, description, priority, categoryId, createdBy, List.of());
    }
}
