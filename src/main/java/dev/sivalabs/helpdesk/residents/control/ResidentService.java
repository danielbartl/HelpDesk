package dev.sivalabs.helpdesk.residents.control;

import dev.sivalabs.helpdesk.residents.entity.Resident;
import dev.sivalabs.helpdesk.residents.entity.ResidentProfileEntity;
import dev.sivalabs.helpdesk.residents.entity.ResidentProfileRepository;
import dev.sivalabs.helpdesk.users.CreateUserCmd;
import dev.sivalabs.helpdesk.users.ProfileFields;
import dev.sivalabs.helpdesk.users.Role;
import dev.sivalabs.helpdesk.users.UserAPI;
import dev.sivalabs.helpdesk.users.UserDto;
import jakarta.validation.Valid;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/**
 * The slice's use cases, for ADMIN only. A {@link CreateResidentCmd} that breaks its rules is rejected with a
 * {@link jakarta.validation.ConstraintViolationException}, an email in use with
 * {@link dev.sivalabs.helpdesk.users.EmailAlreadyExistsException}.
 */
@Service
@Validated
public class ResidentService {
    private final UserAPI userAPI;
    private final ResidentProfileRepository residentProfileRepository;

    ResidentService(UserAPI userAPI, ResidentProfileRepository residentProfileRepository) {
        this.userAPI = userAPI;
        this.residentProfileRepository = residentProfileRepository;
    }

    /** Every resident, active or not, ordered by name. */
    @Transactional(readOnly = true)
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public List<Resident> findResidents() {
        var users = userAPI.findUsersByRole(Role.ROLE_USER);
        var profiles = residentProfileRepository
                .findAllById(users.stream().map(UserDto::id).toList())
                .stream()
                .collect(Collectors.toMap(ResidentProfileEntity::getUserId, Function.identity()));
        return users.stream().map(u -> toResident(u, profiles.get(u.id()))).toList();
    }

    @Transactional
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public void createResident(@Valid CreateResidentCmd cmd) {
        var id = userAPI.createUser(new CreateUserCmd(cmd.name(), cmd.email(), cmd.password(), Role.ROLE_USER));
        residentProfileRepository.save(new ResidentProfileEntity(
                id,
                ProfileFields.clean(cmd.flatNumber()),
                ProfileFields.clean(cmd.mobile()),
                ProfileFields.clean(cmd.permanentAddress())));
    }

    private static Resident toResident(UserDto user, ResidentProfileEntity profile) {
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
