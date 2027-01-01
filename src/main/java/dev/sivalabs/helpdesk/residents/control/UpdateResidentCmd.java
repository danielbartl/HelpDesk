package dev.sivalabs.helpdesk.residents.control;

import dev.sivalabs.helpdesk.users.control.ProfileFields;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/**
 * New details for a resident, with the rules they have to meet (R4.7). The component names are the fields' names on
 * the page, so a violation can be shown next to its field.
 */
public record UpdateResidentCmd(
        Long id,

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        @Nullable
        String name,

        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") @Nullable
        String email,

        @NotBlank(message = "Flat number is required")
        @Size(max = 20, message = "Flat number must be at most 20 characters")
        @Nullable
        String flatNumber,

        @NotBlank(message = "Mobile is required")
        @Pattern(regexp = ProfileFields.MOBILE_PATTERN, message = ProfileFields.MOBILE_MESSAGE)
        @Nullable
        String mobile,

        @Size(max = 500, message = "Permanent address must be at most 500 characters") @Nullable
        String permanentAddress)
        implements Serializable {

    /** Trims the mobile before its rule is checked (R2.8, R4.2): spaces around a valid number don't reject it. */
    public UpdateResidentCmd {
        mobile = mobile == null ? null : mobile.strip();
    }
}
