package dev.sivalabs.helpdesk.shell.boundary;

import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** The signed-in user, as Spring Security holds them: what {@code AccessPolicy} and the services take. */
public final class SignedIn {
    private SignedIn() {}

    public static @Nullable Object principal() {
        Authentication authentication = authentication();
        return authentication == null ? null : authentication.getPrincipal();
    }

    /** Whether someone is signed in, not just an anonymous visitor. */
    public static boolean isSignedIn() {
        Authentication authentication = authentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    /** The user's name, or the name they signed in with when their account has none. */
    public static @Nullable String name() {
        if (principal() instanceof SecurityUser user) {
            return user.getName();
        }
        Authentication authentication = authentication();
        return authentication == null ? null : authentication.getName();
    }

    /** The user's email address, when their account has one. */
    public static @Nullable String email() {
        return principal() instanceof SecurityUser user ? user.getUsername() : null;
    }

    private static @Nullable Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
