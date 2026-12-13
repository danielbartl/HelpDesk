package dev.sivalabs.helpdesk.tickets.control;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** `comment-on-ticket`: {@code authorId}'s comment on the ticket. */
public record AddCommentCmd(
        @NotNull Long ticketId,

        @NotNull Long authorId,

        @NotBlank(message = "Comment cannot be empty")
        @Size(max = 2000, message = "Comment must be at most 2000 characters")
        @Nullable
        String content) {}
