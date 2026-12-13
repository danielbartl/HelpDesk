package dev.sivalabs.helpdesk.tickets.control;

import dev.sivalabs.helpdesk.tickets.entity.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** `update-ticket`: the details an ADMIN can edit; status and assignee have their own operations. */
public record UpdateTicketCmd(
        @NotNull Long id,

        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        @Nullable
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 5000, message = "Description must be at most 5000 characters")
        @Nullable
        String description,

        @NotNull(message = "Priority is required") @Nullable TicketPriority priority,

        @NotNull(message = "Category is required") @Nullable Long categoryId) {}
