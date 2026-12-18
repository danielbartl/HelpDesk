package dev.sivalabs.helpdesk.home.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwIcon;
import dev.sivalabs.helpdesk.shell.boundary.PublicPage;
import dev.sivalabs.helpdesk.shell.boundary.SignedIn;
import org.apache.wicket.Component;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.html.link.ExternalLink;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.springframework.modulith.NamedInterface;

/** What visitors see at the application's address; a signed-in user goes on to their home page. */
// the application shows it at /, so the root package uses it; no other component does
@NamedInterface("landing")
public class LandingPage extends PublicPage {

    public LandingPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Welcome";
    }

    @Override
    protected void onInitialize() {
        if (SignedIn.isSignedIn()) {
            throw new RestartResponseException(HomePage.class);
        }
        super.onInitialize();
        add(signInButton());
    }

    private Component signInButton() {
        return new ExternalLink("signInButton", url("/login"))
                .add(new SwIcon("icon", "log-in"))
                .add(Sw.Behaviors.button().setSize(ButtonBehavior.Size.LARGE));
    }
}
