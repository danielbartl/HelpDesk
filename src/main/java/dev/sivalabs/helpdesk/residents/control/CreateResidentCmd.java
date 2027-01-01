package dev.sivalabs.helpdesk.residents.control;

import dev.sivalabs.helpdesk.users.control.MaxBytes;
import dev.sivalabs.helpdesk.users.control.ProfileFields;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/**
 * A new resident, with the rules it has to meet (R2.5 to R2.9, R2.11). The component names are the fields' names on the
 * page, so a violation can be shown next to its field.
 */
public record CreateResidentCmd(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        @Nullable
        String name,

        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") @Nullable
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, message = "Password must be at least 8 characters")
        @MaxBytes(value = ProfileFields.PASSWORD_MAX_BYTES, message = ProfileFields.PASSWORD_TOO_LONG)
        @Nullable
        String password,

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

    /** Trims the mobile before its rule is checked (R2.3, R2.8): spaces around a valid number don't reject it. */
    public CreateResidentCmd {
        mobile = mobile == null ? null : mobile.strip();
    }
}
