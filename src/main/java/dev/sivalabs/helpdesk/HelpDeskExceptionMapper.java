package dev.sivalabs.helpdesk;

import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import org.apache.wicket.DefaultExceptionMapper;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.http.handler.ErrorCodeRequestHandler;
import org.springframework.security.access.AccessDeniedException;

/**
 * Answers the services' refusals the way Spring MVC does: what a use case reports as not found is a 404, what it
 * refuses a 403, both shown by the application's error pages. Pages and resources then need no handling of their own.
 * Everything else is Wicket's as usual.
 */
class HelpDeskExceptionMapper extends DefaultExceptionMapper {
    private static final int FORBIDDEN = 403;
    private static final int NOT_FOUND = 404;

    @Override
    public IRequestHandler map(Exception exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ResourceNotFoundException) {
                return new ErrorCodeRequestHandler(NOT_FOUND);
            }
            if (cause instanceof AccessDeniedException) {
                return new ErrorCodeRequestHandler(FORBIDDEN);
            }
        }
        return super.map(exception);
    }
}
