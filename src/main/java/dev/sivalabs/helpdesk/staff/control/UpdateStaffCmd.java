package dev.sivalabs.helpdesk.staff.control;

import dev.sivalabs.helpdesk.users.control.ProfileFields;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * New details and categories for a staff member, with the rules they have to meet (R3.5). The component names are the
 * fields' names on the page, so a violation can be shown next to its field.
 */
public record UpdateStaffCmd(
        Long id,

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        @Nullable
        String name,

        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") @Nullable
        String email,

        @NotBlank(message = "Mobile is required")
        @Pattern(regexp = ProfileFields.MOBILE_PATTERN, message = ProfileFields.MOBILE_MESSAGE)
        @Nullable
        String mobile,

        @Size(max = 500, message = "Permanent address must be at most 500 characters") @Nullable
        String permanentAddress,

        Set<Long> categoryIds)
        implements Serializable {

    /** Trims the mobile before its rule is checked (R2.8); no categories means the staff member handles none. */
    public UpdateStaffCmd {
        mobile = mobile == null ? null : mobile.strip();
        categoryIds = categoryIds == null ? Set.of() : Set.copyOf(categoryIds);
    }
}
