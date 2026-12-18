package dev.sivalabs.helpdesk.staff.boundary;

import dev.sivalabs.helpdesk.staff.control.CreateStaffCmd;
import dev.sivalabs.helpdesk.staff.control.StaffDirectory;
import dev.sivalabs.helpdesk.staff.control.UpdateStaffCmd;
import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/**
 * The staff pages' entry point: each use case in its own transaction, changes for ADMIN only. A command that breaks
 * its rules is rejected with a {@link jakarta.validation.ConstraintViolationException}.
 */
@Component
@Validated
public class Staff {
    private final StaffDirectory directory;

    Staff(StaffDirectory directory) {
        this.directory = directory;
    }

    /** Every staff member, active or not, ordered by name. */
    @Transactional(readOnly = true)
    public List<StaffMember> findStaffMembers() {
        return directory.findStaffMembers();
    }

    @Transactional(readOnly = true)
    public StaffMember getStaffMember(Long id) {
        return directory.getStaffMember(id);
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void createStaffMember(@Valid CreateStaffCmd cmd) {
        directory.createStaffMember(cmd);
    }

    /**
     * Updates a staff member's details and the categories they handle. Newly added categories must be active;
     * already assigned categories that were deactivated since may be kept.
     */
    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void updateStaffMember(@Valid UpdateStaffCmd cmd) {
        directory.updateStaffMember(cmd);
    }

    /** Deactivating an active staff member publishes {@link StaffDeactivatedEvent}. */
    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void setStaffActive(Long id, boolean active) {
        directory.setStaffActive(id, active);
    }
}
