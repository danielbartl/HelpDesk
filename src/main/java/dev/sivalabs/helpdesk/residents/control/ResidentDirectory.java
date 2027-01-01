package dev.sivalabs.helpdesk.residents.control;

import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.residents.entity.ResidentProfileEntity;
import dev.sivalabs.helpdesk.residents.entity.ResidentProfileRepository;
import dev.sivalabs.helpdesk.users.control.CreateUserCmd;
import dev.sivalabs.helpdesk.users.control.ProfileFields;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.UserAccount;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The residents and their profiles, without transactions or authorization, which the caller's boundary brings. An
 * email in use is rejected with {@link dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException}, an unknown
 * resident with {@link ResidentNotFoundException}.
 */
@Component
public class ResidentDirectory {
    private static final Logger LOG = LoggerFactory.getLogger(ResidentDirectory.class);

    private final UserAccounts userAccounts;
    private final ResidentProfileRepository residentProfileRepository;

    ResidentDirectory(UserAccounts userAccounts, ResidentProfileRepository residentProfileRepository) {
        this.userAccounts = userAccounts;
        this.residentProfileRepository = residentProfileRepository;
    }

    /** Every resident, active or not, ordered by name. */
    public List<Resident> findResidents() {
        var users = userAccounts.findUsersByRole(Role.ROLE_USER);
        var profiles = residentProfileRepository
                .findAllById(users.stream().map(UserAccount::id).toList())
                .stream()
                .collect(Collectors.toMap(ResidentProfileEntity::getUserId, Function.identity()));
        return users.stream().map(u -> toResident(u, profiles.get(u.id()))).toList();
    }

    public void createResident(CreateResidentCmd cmd) {
        var id = userAccounts.createUser(new CreateUserCmd(cmd.name(), cmd.email(), cmd.password(), Role.ROLE_USER));
        residentProfileRepository.save(new ResidentProfileEntity(
                id,
                ProfileFields.clean(cmd.flatNumber()),
                ProfileFields.clean(cmd.mobile()),
                ProfileFields.clean(cmd.permanentAddress())));
    }

    public Resident getResident(Long id) {
        return toResident(
                loadResident(id), residentProfileRepository.findById(id).orElse(null));
    }

    /** Changes every detail but the password; an inactive resident stays inactive. */
    public void updateResident(UpdateResidentCmd cmd) {
        loadResident(cmd.id());
        userAccounts.updateNameAndEmail(cmd.id(), cmd.name(), cmd.email());
        var flatNumber = ProfileFields.clean(cmd.flatNumber());
        var mobile = ProfileFields.clean(cmd.mobile());
        var address = ProfileFields.clean(cmd.permanentAddress());
        residentProfileRepository
                .findById(cmd.id())
                .ifPresentOrElse(
                        profile -> profile.change(flatNumber, mobile, address),
                        () -> residentProfileRepository.save(
                                new ResidentProfileEntity(cmd.id(), flatNumber, mobile, address)));
        LOG.info("Resident {} updated", cmd.id());
    }

    /** Lets a resident sign in, or stops them; repeating it changes nothing. */
    public void setResidentActive(Long id, boolean active) {
        loadResident(id);
        userAccounts.setActive(id, active);
        LOG.info("Resident {} {}", id, active ? "activated" : "deactivated");
    }

    private UserAccount loadResident(Long id) {
        return userAccounts
                .findById(id)
                .filter(user -> user.role() == Role.ROLE_USER)
                .orElseThrow(() -> new ResidentNotFoundException("Resident " + id + " not found"));
    }

    private static Resident toResident(UserAccount user, ResidentProfileEntity profile) {
        return new Resident(
                user.id(),
                user.name(),
                user.email(),
                user.active(),
                user.createdAt(),
                profile == null ? null : profile.getFlatNumber(),
                profile == null ? null : profile.getMobile(),
                profile == null ? null : profile.getPermanentAddress());
    }
}
