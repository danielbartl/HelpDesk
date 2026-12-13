/// What other slices may use: `StaffAPI` with `StaffDto`, and the staff pages. The slice's event,
/// `StaffDeactivatedEvent`, lives in `entity` and is exposed on its own as the `events` named interface.
@NamedInterface("boundary")
package dev.sivalabs.helpdesk.staff.boundary;

import org.springframework.modulith.NamedInterface;
