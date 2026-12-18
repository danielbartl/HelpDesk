/// What other components call: `StaffDirectory`, which answers with `StaffMember` records, without transactions or
/// authorization, which the caller's boundary brings. `StaffDeactivatedEvent` lives in `entity` and is exposed on its
/// own as the `events` named interface.
@NamedInterface("control")
package dev.sivalabs.helpdesk.staff.control;

import org.springframework.modulith.NamedInterface;
