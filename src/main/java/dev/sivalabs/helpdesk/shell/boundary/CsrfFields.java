package dev.sivalabs.helpdesk.shell.boundary;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.apache.wicket.request.cycle.RequestCycle;
import org.springframework.security.web.csrf.CsrfToken;

/**
 * Spring Security's CSRF token for this request, as hidden fields: for the forms that post to Spring Security itself,
 * signing in and signing out. Wicket's own forms need none.
 */
public final class CsrfFields {
    private CsrfFields() {}

    public static Map<String, String> ofThisRequest() {
        var request = (HttpServletRequest) RequestCycle.get().getRequest().getContainerRequest();
        var token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return token == null ? Map.of() : Map.of(token.getParameterName(), token.getToken());
    }
}
