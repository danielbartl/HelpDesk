package dev.sivalabs.helpdesk.staff.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/** Where the staff pages live. */
@Component
class StaffMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/admin/staff", StaffPage.class);
        application.mountPage("/admin/staff/new", AddStaffMemberPage.class);
        application.mountPage("/admin/staff/${id}/edit", EditStaffMemberPage.class);
    }
}
