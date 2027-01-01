package dev.sivalabs.helpdesk.users.control;

import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.UserAccount;
import dev.sivalabs.helpdesk.users.entity.UserContact;
import dev.sivalabs.helpdesk.users.entity.UserEntity;
import dev.sivalabs.helpdesk.users.entity.UserRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * The user accounts other components create and read: staff members and residents have one each. Runs in the
 * caller's transaction.
 */
@Component
public class UserAccounts {
    private static final Logger LOG = LoggerFactory.getLogger(UserAccounts.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    UserAccounts(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Optional<UserAccount> findById(Long id) {
        return userRepository.findById(id).map(UserAccounts::toUserAccount);
    }

    /** Every user with the role, active or not, ordered by name. */
    public List<UserAccount> findUsersByRole(Role role) {
        return userRepository.findByRoleOrderByNameAsc(role).stream()
                .map(UserAccounts::toUserAccount)
                .toList();
    }

    /**
     * Creates an account and returns its id.
     *
     * @throws EmailAlreadyExistsException when the email address is in use
     */
    public Long createUser(CreateUserCmd cmd) {
        var email = normalise(cmd.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            LOG.warn("Creating a {} account refused: the email address is already in use", cmd.role());
            throw new EmailAlreadyExistsException(email);
        }
        var user = new UserEntity();
        user.setName(cmd.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(cmd.password()));
        user.setRole(cmd.role());
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        LOG.info("Created {} account {}", cmd.role(), user.getId());
        return user.getId();
    }

    /** @throws EmailAlreadyExistsException when another user has the email address */
    public void updateNameAndEmail(Long id, String name, String email) {
        var user = load(id);
        var normalised = normalise(email);
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(normalised, id)) {
            throw new EmailAlreadyExistsException(normalised);
        }
        user.setName(name.trim());
        user.setEmail(normalised);
    }

    /** Activates or deactivates an account; deactivated users cannot sign in, and who is signed in is signed out. */
    public void setActive(Long id, boolean active) {
        load(id).setActive(active);
        userRepository.flush();
    }

    public boolean isDeactivated(Long id) {
        return userRepository.existsByIdAndActiveFalse(id);
    }

    /** Names and email addresses by user id, of deactivated users too; ids that do not exist are left out. */
    public Map<Long, UserContact> findContactsByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(
                        UserEntity::getId, u -> new UserContact(u.getId(), u.getName(), u.getEmail(), u.isActive())));
    }

    /** Display names by user id; ids that do not exist are left out. */
    public Map<Long, String> findNamesByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getName));
    }

    private UserEntity load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new UserNotFoundException("User " + id + " not found"));
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static UserAccount toUserAccount(UserEntity user) {
        return new UserAccount(
                user.getId(), user.getName(), user.getEmail(), user.getRole(), user.isActive(), user.getCreatedAt());
    }
}
