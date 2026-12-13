package dev.sivalabs.helpdesk.shell.boundary;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** The signed-in user, as Spring Security holds them: what {@code AccessPolicy} and the services take. */
public final class SignedIn {
    private SignedIn() {}

    public static @Nullable Object principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? null : authentication.getPrincipal();
    }
}
