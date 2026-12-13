package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.behaviors.AlertBehavior;
import dev.jbaby.shadwick.components.SwAlert;
import dev.jbaby.shadwick.components.SwLoginForm;
import org.apache.wicket.Component;
import org.apache.wicket.request.flow.RedirectToUrlException;
import org.apache.wicket.request.mapper.parameter.PageParameters;

/**
 * The sign-in page. Its form posts to Spring Security's form login at {@code /login}, with Spring's CSRF token, which
 * comes back here with {@code ?error} when the email or password is wrong and sends a signed-in user to
 * {@code /home}.
 */
public class LoginPage extends PublicPage {

    public LoginPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Login";
    }

    @Override
    protected void onInitialize() {
        if (SignedIn.isSignedIn()) {
            throw new RedirectToUrlException(url("/home"));
        }
        super.onInitialize();
        add(loggedOut(), login());
    }

    private Component loggedOut() {
        return new SwAlert("loggedOut", "You have been logged out.", AlertBehavior.Variant.DEFAULT)
                .setVisible(!getPageParameters().get("logout").isNull());
    }

    private Component login() {
        return new SwLoginForm("login")
                .setUsernameLabel("Email")
                .setSignInUrl("/login")
                .setSignInFields(CsrfFields::ofThisRequest)
                .setFailed(!getPageParameters().get("error").isNull());
    }
}
