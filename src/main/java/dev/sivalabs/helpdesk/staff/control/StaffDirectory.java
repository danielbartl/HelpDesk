package dev.sivalabs.helpdesk.staff.control;

import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.staff.entity.StaffCategoryRepository;
import dev.sivalabs.helpdesk.staff.entity.StaffDeactivatedEvent;
import dev.sivalabs.helpdesk.staff.entity.StaffMember;
import dev.sivalabs.helpdesk.staff.entity.StaffProfileEntity;
import dev.sivalabs.helpdesk.staff.entity.StaffProfileRepository;
import dev.sivalabs.helpdesk.users.control.CreateUserCmd;
import dev.sivalabs.helpdesk.users.control.ProfileFields;
import dev.sivalabs.helpdesk.users.control.UserAccounts;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.UserAccount;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * The staff members and the categories they handle, without transactions or authorization, which the caller's
 * boundary brings. An email in use is rejected with {@link dev.sivalabs.helpdesk.users.control.EmailAlreadyExistsException},
 * an unknown staff member with {@link StaffMemberNotFoundException}.
 */
@Component
public class StaffDirectory {
    private static final Logger LOG = LoggerFactory.getLogger(StaffDirectory.class);

    private final UserAccounts userAccounts;
    private final CategoryCatalog categoryCatalog;
    private final StaffProfileRepository staffProfileRepository;
    private final StaffCategoryRepository staffCategoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    StaffDirectory(
            UserAccounts userAccounts,
            CategoryCatalog categoryCatalog,
            StaffProfileRepository staffProfileRepository,
            StaffCategoryRepository staffCategoryRepository,
            ApplicationEventPublisher eventPublisher) {
        this.userAccounts = userAccounts;
        this.categoryCatalog = categoryCatalog;
        this.staffProfileRepository = staffProfileRepository;
        this.staffCategoryRepository = staffCategoryRepository;
        this.eventPublisher = eventPublisher;
    }

    /** Every staff member, active or not, ordered by name. */
    public List<StaffMember> findStaffMembers() {
        var users = userAccounts.findUsersByRole(Role.ROLE_STAFF);
        var ids = users.stream().map(UserAccount::id).toList();
        var profiles = staffProfileRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(StaffProfileEntity::getUserId, Function.identity()));
        var categories = staffCategoryRepository.findCategoryIds(ids);
        return users.stream().map(u -> toStaffMember(u, profiles, categories)).toList();
    }

    public StaffMember getStaffMember(Long id) {
        var user = loadStaff(id);
        var profiles =
                staffProfileRepository.findById(id).map(p -> Map.of(id, p)).orElse(Map.of());
        return toStaffMember(user, profiles, staffCategoryRepository.findCategoryIds(List.of(id)));
    }

    /** Ids of active staff members who handle the category, in ascending order. */
    public List<Long> findActiveStaffIdsHandling(Long categoryId) {
        var candidates = staffCategoryRepository.findStaffIdsByCategoryId(categoryId);
        if (candidates.isEmpty()) {
            return List.of();
        }
        var active = userAccounts.findUsersByRole(Role.ROLE_STAFF).stream()
                .filter(UserAccount::active)
                .map(UserAccount::id)
                .collect(Collectors.toSet());
        return candidates.stream().filter(active::contains).toList();
    }

    public void createStaffMember(CreateStaffCmd cmd) {
        var id = userAccounts.createUser(new CreateUserCmd(cmd.name(), cmd.email(), cmd.password(), Role.ROLE_STAFF));
        staffProfileRepository.save(new StaffProfileEntity(
                id, ProfileFields.clean(cmd.mobile()), ProfileFields.clean(cmd.permanentAddress())));
    }

    /**
     * Updates a staff member's details and the categories they handle. Newly added categories must be active;
     * already assigned categories that were deactivated since may be kept.
     */
    public void updateStaffMember(UpdateStaffCmd cmd) {
        loadStaff(cmd.id());
        var assigned =
                staffCategoryRepository.findCategoryIds(List.of(cmd.id())).getOrDefault(cmd.id(), Set.of());
        var allowed = new HashSet<>(assigned);
        categoryCatalog.findActiveCategories().forEach(c -> allowed.add(c.id()));
        if (!allowed.containsAll(cmd.categoryIds())) {
            throw new InvalidCategoryException();
        }
        userAccounts.updateNameAndEmail(cmd.id(), cmd.name(), cmd.email());
        staffCategoryRepository.replaceCategoryIds(cmd.id(), cmd.categoryIds());
        var mobile = ProfileFields.clean(cmd.mobile());
        var address = ProfileFields.clean(cmd.permanentAddress());
        staffProfileRepository
                .findById(cmd.id())
                .ifPresentOrElse(
                        p -> {
                            p.setMobile(mobile);
                            p.setPermanentAddress(address);
                        },
                        () -> staffProfileRepository.save(new StaffProfileEntity(cmd.id(), mobile, address)));
        LOG.info("Staff member {} updated; handles categories {}", cmd.id(), cmd.categoryIds());
    }

    /** Deactivating an active staff member publishes {@link StaffDeactivatedEvent}. */
    public void setStaffActive(Long id, boolean active) {
        var staff = loadStaff(id);
        var deactivating = staff.active() && !active;
        userAccounts.setActive(id, active);
        LOG.info("Staff member {} {}", id, active ? "activated" : "deactivated");
        if (deactivating) {
            eventPublisher.publishEvent(new StaffDeactivatedEvent(id));
        }
    }

    /** Whether the id is a staff member who is active (and so can be given tickets). */
    public boolean isActiveStaff(Long id) {
        return userAccounts
                .findById(id)
                .filter(u -> u.role() == Role.ROLE_STAFF)
                .map(UserAccount::active)
                .orElse(false);
    }

    private UserAccount loadStaff(Long id) {
        return userAccounts
                .findById(id)
                .filter(u -> u.role() == Role.ROLE_STAFF)
                .orElseThrow(() -> new StaffMemberNotFoundException("Staff member " + id + " not found"));
    }

    private static StaffMember toStaffMember(
            UserAccount user, Map<Long, StaffProfileEntity> profiles, Map<Long, Set<Long>> categories) {
        var profile = profiles.get(user.id());
        return new StaffMember(
                user.id(),
                user.name(),
                user.email(),
                user.active(),
                Set.copyOf(categories.getOrDefault(user.id(), Set.of())),
                user.createdAt(),
                profile == null ? null : profile.getMobile(),
                profile == null ? null : profile.getPermanentAddress());
    }
}
