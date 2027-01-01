package dev.sivalabs.helpdesk.categories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.categories.boundary.Categories;
import dev.sivalabs.helpdesk.categories.control.CategoryCatalog;
import dev.sivalabs.helpdesk.categories.control.CategoryNameAlreadyExistsException;
import dev.sivalabs.helpdesk.categories.control.CategoryNotFoundException;
import dev.sivalabs.helpdesk.categories.entity.Category;
import dev.sivalabs.helpdesk.users.entity.Role;
import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;

/**
 * The categories component's requirements (see its {@code package-info.java}), one or more tests each.
 *
 * <p>Every test starts with the seeded categories ({@link #SEEDED}), all active, and with the administrator signed
 * in, unless its given says otherwise.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
class CategoriesTests extends BaseIT {
    static final List<String> SEEDED =
            List.of("Carpentry", "Electrical", "Gardening", "Housekeeping", "Lift Maintenance", "Plumbing", "Security");

    @Autowired
    Categories categories;

    @Autowired
    CategoryCatalog categoryCatalog;

    // R1: List categories

    @Test
    @DisplayName("R1.1 — lists every category, active and inactive, ordered by name")
    void givenAnInactiveCategory_whenListingCategories_thenEveryCategoryIsListedByName() {
        // given
        deactivate("Electrical");

        // when
        var listed = categories.findAllCategories();

        // then
        assertThat(listed).extracting(Category::name).isEqualTo(SEEDED);
    }

    // R2: Add a category

    @Test
    @DisplayName("R2.1 — stores an added category as active, with its name trimmed")
    void givenANameWithSurroundingSpaces_whenAddingACategory_thenItIsStoredAsActiveWithTheNameTrimmed() {
        // given
        var name = "  Pest Control ";

        // when
        categories.createCategory(name, "Termites and rodents");

        // then
        assertThat(category("Pest Control").active()).isTrue();
        assertThat(category("Pest Control").description()).isEqualTo("Termites and rodents");
    }

    @Test
    @DisplayName("R2.2 — stores a category added with a blank description without one")
    void givenABlankDescription_whenAddingACategory_thenItIsStoredWithoutADescription() {
        // given
        var description = "   ";

        // when
        categories.createCategory("Pest Control", description);

        // then
        assertThat(category("Pest Control").description()).isNull();
    }

    @Test
    @DisplayName("R2.3 — rejects a category with a blank name")
    void givenABlankName_whenAddingACategory_thenTheCategoryIsRejected() {
        // given
        var name = "   ";

        // when
        var rejection = catchThrowable(() -> categories.createCategory(name, "Termites and rodents"));

        // then
        assertThat(rejection).isInstanceOf(IllegalArgumentException.class);
        assertThat(categoryNames()).isEqualTo(SEEDED);
    }

    @Test
    @DisplayName("R2.4 — rejects a name longer than 100 characters")
    void givenANameOf101Characters_whenAddingACategory_thenTheCategoryIsRejected() {
        // given
        var name = "x".repeat(101);

        // when
        var rejection = catchThrowable(() -> categories.createCategory(name, ""));

        // then
        assertThat(rejection).isInstanceOf(IllegalArgumentException.class);
        assertThat(categoryNames()).isEqualTo(SEEDED);
    }

    @Test
    @DisplayName("R2.4 — rejects a description longer than 500 characters")
    void givenADescriptionOf501Characters_whenAddingACategory_thenTheCategoryIsRejected() {
        // given
        var description = "x".repeat(501);

        // when
        var rejection = catchThrowable(() -> categories.createCategory("Pest Control", description));

        // then
        assertThat(rejection).isInstanceOf(IllegalArgumentException.class);
        assertThat(categoryNames()).isEqualTo(SEEDED);
    }

    @Test
    @DisplayName("R2.4 — accepts a name of 100 and a description of 500 characters")
    void givenANameOf100AndADescriptionOf500Characters_whenAddingACategory_thenItIsStored() {
        // given
        var name = "x".repeat(100);
        var description = "y".repeat(500);

        // when
        categories.createCategory(name, description);

        // then
        assertThat(category(name).description()).isEqualTo(description);
    }

    @Test
    @DisplayName("R2.5 — rejects a category whose name another one has, ignoring case")
    void givenACategoryPlumbing_whenAddingOneNamedPlumbingInLowerCase_thenTheCategoryIsRejected() {
        // given
        var plumbing = category("Plumbing");

        // when
        var rejection =
                catchThrowable(() -> categories.createCategory(plumbing.name().toLowerCase(), ""));

        // then
        assertThat(rejection).isInstanceOf(CategoryNameAlreadyExistsException.class);
        assertThat(categoryNames()).isEqualTo(SEEDED);
    }

    // R3: Update a category

    @Test
    @DisplayName("R3.1 — stores an updated category's new name and description")
    void givenACategory_whenUpdatingItsNameAndDescription_thenTheNewValuesAreStored() {
        // given
        var plumbing = category("Plumbing");

        // when
        categories.updateCategory(plumbing.id(), "Plumbing and Water", "Pipes, taps and water supply");

        // then
        assertThat(categories.category(plumbing.id()).name()).isEqualTo("Plumbing and Water");
        assertThat(categories.category(plumbing.id()).description()).isEqualTo("Pipes, taps and water supply");
    }

    @Test
    @DisplayName("R3.2 — rejects an update to a name another category has, ignoring case")
    void givenTwoCategories_whenRenamingOneToTheOthersNameInUpperCase_thenTheUpdateIsRejected() {
        // given
        var plumbing = category("Plumbing");
        var electrical = category("Electrical");

        // when
        var rejection = catchThrowable(
                () -> categories.updateCategory(plumbing.id(), electrical.name().toUpperCase(), ""));

        // then
        assertThat(rejection).isInstanceOf(CategoryNameAlreadyExistsException.class);
        assertThat(categories.category(plumbing.id()).name()).isEqualTo("Plumbing");
    }

    @Test
    @DisplayName("R3.3 — accepts an update to the category's own name in another case")
    void givenACategory_whenRenamingItToItsOwnNameInUpperCase_thenTheUpdateIsAccepted() {
        // given
        var plumbing = category("Plumbing");

        // when
        categories.updateCategory(plumbing.id(), plumbing.name().toUpperCase(), "");

        // then
        assertThat(categories.category(plumbing.id()).name()).isEqualTo("PLUMBING");
    }

    @Test
    @DisplayName("R3.4 — reports a category that does not exist as not found, when opened")
    void givenNoCategoryWithAnId_whenOpeningIt_thenItIsReportedAsNotFound() {
        // given
        var unknownId = 9999L;

        // when
        var outcome = catchThrowable(() -> categories.category(unknownId));

        // then
        assertThat(outcome).isInstanceOf(CategoryNotFoundException.class);
    }

    @Test
    @DisplayName("R3.4 — reports a category that does not exist as not found, when updated")
    void givenNoCategoryWithAnId_whenUpdatingIt_thenItIsReportedAsNotFound() {
        // given
        var unknownId = 9999L;

        // when
        var outcome = catchThrowable(() -> categories.updateCategory(unknownId, "Pest Control", ""));

        // then
        assertThat(outcome).isInstanceOf(CategoryNotFoundException.class);
        assertThat(categoryNames()).isEqualTo(SEEDED);
    }

    // R4: Deactivate and activate a category

    @Test
    @DisplayName("R4.1 — no longer offers a deactivated category as active")
    void givenAnActiveCategory_whenDeactivatingIt_thenItIsNoLongerOfferedAsActive() {
        // given
        var electrical = category("Electrical");

        // when
        categories.setActive(electrical.id(), false);

        // then
        assertThat(categoryCatalog.findActiveCategories())
                .extracting(Category::name)
                .doesNotContain("Electrical");
        assertThat(categoryCatalog.isActiveCategory(electrical.id())).isFalse();
    }

    @Test
    @DisplayName("R4.2 — still lists a deactivated category")
    void givenAnActiveCategory_whenDeactivatingIt_thenItIsStillListedAsInactive() {
        // given
        var electrical = category("Electrical");

        // when
        categories.setActive(electrical.id(), false);

        // then
        assertThat(categoryNames()).contains("Electrical");
        assertThat(category("Electrical").active()).isFalse();
    }

    @Test
    @DisplayName("R4.3 — offers a reactivated category as active again")
    void givenADeactivatedCategory_whenActivatingIt_thenItIsOfferedAsActiveAgain() {
        // given
        var electrical = deactivate("Electrical");

        // when
        categories.setActive(electrical.id(), true);

        // then
        assertThat(categoryCatalog.findActiveCategories())
                .extracting(Category::name)
                .contains("Electrical");
        assertThat(categoryCatalog.isActiveCategory(electrical.id())).isTrue();
    }

    @ParameterizedTest(name = "active: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("R4.4 — reports a category that does not exist as not found, when deactivated or activated")
    void givenNoCategoryWithAnId_whenDeactivatingOrActivatingIt_thenItIsReportedAsNotFound(boolean active) {
        // given
        var unknownId = 9999L;

        // when
        var outcome = catchThrowable(() -> categories.setActive(unknownId, active));

        // then
        assertThat(outcome).isInstanceOf(CategoryNotFoundException.class);
    }

    @ParameterizedTest(name = "active: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("R4.5 — changes nothing when a category is deactivated or activated again")
    void givenACategoryThatIsSoAlready_whenDeactivatingOrActivatingItAgain_thenNothingChanges(boolean active) {
        // given
        var electrical = category("Electrical");
        categories.setActive(electrical.id(), active);
        var before = categories.findAllCategories();

        // when
        categories.setActive(electrical.id(), active);

        // then
        assertThat(categories.findAllCategories()).isEqualTo(before);
        assertThat(category("Electrical").active()).isEqualTo(active);
    }

    // R5: Only an admin manages categories

    @Test
    @DisplayName("R5.1 — refuses a staff member who adds a category")
    void givenAStaffMemberSignedIn_whenAddingACategory_thenTheChangeIsRefused() {
        // given
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> categories.createCategory("Pest Control", ""));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(categoryNames()).isEqualTo(SEEDED);
    }

    @Test
    @DisplayName("R5.1 — refuses a staff member who updates a category")
    void givenAStaffMemberSignedIn_whenUpdatingACategory_thenTheChangeIsRefused() {
        // given
        var plumbing = category("Plumbing");
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> categories.updateCategory(plumbing.id(), "Water", ""));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(categories.category(plumbing.id()).name()).isEqualTo("Plumbing");
    }

    @Test
    @DisplayName("R5.1 — refuses a staff member who deactivates a category")
    void givenAStaffMemberSignedIn_whenDeactivatingACategory_thenTheChangeIsRefused() {
        // given
        var electrical = category("Electrical");
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> categories.setActive(electrical.id(), false));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(categoryCatalog.isActiveCategory(electrical.id())).isTrue();
    }

    @Test
    @DisplayName("R5.1 — refuses a staff member who activates a category")
    void givenADeactivatedCategoryAndAStaffMemberSignedIn_whenActivatingIt_thenTheChangeIsRefused() {
        // given
        var electrical = deactivate("Electrical");
        signInAsStaffMember();

        // when
        var refusal = catchThrowable(() -> categories.setActive(electrical.id(), true));

        // then
        assertThat(refusal).isInstanceOf(AccessDeniedException.class);
        assertThat(categoryCatalog.isActiveCategory(electrical.id())).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/categories", "/admin/categories/new", "/admin/categories/1/edit"})
    @DisplayName("R5.2 — refuses a staff member access to the category pages")
    void givenAStaffMemberSignedIn_whenOpeningACategoryPage_thenAccessIsRefused(String page) {
        // given
        signInAsStaffMember();

        // when
        var response = mvc.get().uri(page);

        // then
        assertThat(response).hasStatus(403);
    }

    @Test
    @DisplayName("R5.2 — refuses a staff member who posts to the category pages")
    void givenAStaffMemberSignedIn_whenPostingToTheCategoriesPage_thenAccessIsRefused() {
        // given
        signInAsStaffMember();

        // when
        var response = mvc.post().uri("/admin/categories").with(csrf());

        // then
        assertThat(response).hasStatus(403);
    }

    // R6: Offer categories to other components

    @Test
    @DisplayName("R6.1 — offers the active categories to other components, ordered by name")
    void givenAnInactiveCategory_whenAnotherSliceAsksForTheActiveCategories_thenTheActiveOnesAreOfferedByName() {
        // given
        deactivate("Carpentry");

        // when
        var offered = categoryCatalog.findActiveCategories();

        // then
        assertThat(offered)
                .extracting(Category::name)
                .containsExactly("Electrical", "Gardening", "Housekeeping", "Lift Maintenance", "Plumbing", "Security");
    }

    @Test
    @DisplayName("R6.2 — tells other components that an active category is active")
    void givenAnActiveCategory_whenAnotherSliceAsksWhetherItIsActive_thenTheAnswerIsYes() {
        // given
        var plumbing = category("Plumbing");

        // when
        var active = categoryCatalog.isActiveCategory(plumbing.id());

        // then
        assertThat(active).isTrue();
    }

    @Test
    @DisplayName("R6.2 — tells other components that a category which does not exist is not active")
    void givenNoCategoryWithAnId_whenAnotherSliceAsksWhetherItIsActive_thenTheAnswerIsNo() {
        // given
        var unknownId = 9999L;

        // when
        var active = categoryCatalog.isActiveCategory(unknownId);

        // then
        assertThat(active).isFalse();
    }

    // The vocabulary the tests above are written in

    Category category(String name) {
        return categories.findAllCategories().stream()
                .filter(category -> category.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No category named " + name));
    }

    List<String> categoryNames() {
        return categories.findAllCategories().stream().map(Category::name).toList();
    }

    Category deactivate(String name) {
        var category = category(name);
        categories.setActive(category.id(), false);
        return category;
    }

    static void signInAsStaffMember() {
        var staff = new SecurityUser(99L, "Anita Staff", "anita.staff@example.com", "secret", Role.ROLE_STAFF);
        TestSecurityContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(staff, null, staff.getAuthorities()));
    }
}
