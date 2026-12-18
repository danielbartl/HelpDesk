package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.tickets.control.TicketDesk;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Hands a deactivated staff member's open tickets over to others, in the deactivating transaction. */
@Component
class StaffDeactivationListener {
    private final TicketDesk desk;

    StaffDeactivationListener(TicketDesk desk) {
        this.desk = desk;
    }

    @EventListener
    @Transactional
    public void on(StaffDeactivatedEvent event) {
        desk.onStaffDeactivated(event);
    }
}
