package dev.sivalabs.helpdesk.home.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the home page lives; the landing page is the application's home page, at {@code /}. */
@Component
class HomeMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/home", HomePage.class);
    }
}
