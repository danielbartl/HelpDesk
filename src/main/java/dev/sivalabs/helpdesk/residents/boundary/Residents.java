package dev.sivalabs.helpdesk.residents.boundary;

import dev.sivalabs.helpdesk.residents.control.CreateResidentCmd;
import dev.sivalabs.helpdesk.residents.control.ResidentDirectory;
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
 * dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException}.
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
}
