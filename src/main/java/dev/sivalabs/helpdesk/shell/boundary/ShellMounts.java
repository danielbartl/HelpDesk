package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the sign-in page lives. */
@Component
class ShellMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/login", LoginPage.class);
    }
}
