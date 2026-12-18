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
import org.springframework.stereotype.Component;

/** The residents and their profiles, without transactions or authorization, which the caller's boundary brings. */
@Component
public class ResidentDirectory {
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
