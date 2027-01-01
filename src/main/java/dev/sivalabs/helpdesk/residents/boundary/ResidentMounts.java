package dev.sivalabs.helpdesk.residents.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the resident pages live. */
@Component
class ResidentMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/admin/residents", ResidentsPage.class);
        application.mountPage("/admin/residents/new", AddResidentPage.class);
        application.mountPage("/admin/residents/${id}/edit", EditResidentPage.class);
    }
}
