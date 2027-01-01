package dev.sivalabs.helpdesk.residents.boundary;

import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.control.ResidentDirectory;
import dev.sivalabs.helpdesk.residents.control.UpdateResidentCmd;
import dev.sivalabs.helpdesk.residents.entity.Resident;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/**
 * The resident pages' entry point: each use case in its own transaction, for ADMIN only. A command that breaks its
 * rules is rejected with a {@link jakarta.validation.ConstraintViolationException}, an email in use with {@link
 * dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException}, an unknown resident with {@link
 * dev.sivalabs.helpdesk.residents.control.ResidentNotFoundException}.
 */
@Component
@Validated
public class Residents {
    private final ResidentDirectory residentDirectory;

    Residents(ResidentDirectory residentDirectory) {
        this.residentDirectory = residentDirectory;
    }

    /** Every resident, active or not, ordered by name. */
    @Transactional(readOnly = true)
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public List<Resident> findResidents() {
        return residentDirectory.findResidents();
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void createResident(@Valid CreateResidentCmd cmd) {
        residentDirectory.createResident(cmd);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public Resident getResident(Long id) {
        return residentDirectory.getResident(id);
    }

    /** Changes every detail but the password, of an inactive resident too. */
    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void updateResident(@Valid UpdateResidentCmd cmd) {
        residentDirectory.updateResident(cmd);
    }

    /** Lets a resident sign in, or stops them; one who is signed in when deactivated is signed out. */
    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void setResidentActive(Long id, boolean active) {
        residentDirectory.setResidentActive(id, active);
    }
}
