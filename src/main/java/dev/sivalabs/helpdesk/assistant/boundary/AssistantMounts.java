package dev.sivalabs.helpdesk.assistant.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the assistant page lives. */
@Component
class AssistantMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/assistant", AssistantPage.class);
    }
}
