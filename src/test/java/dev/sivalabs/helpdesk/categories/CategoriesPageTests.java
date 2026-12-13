package dev.sivalabs.helpdesk.categories;

import static dev.jbaby.wicket.testkit.locator.Locator.byLabel;
import static dev.jbaby.wicket.testkit.locator.Locator.locate;
import static org.apache.wicket.feedback.FeedbackMessage.ERROR;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jbaby.wicket.testkit.WicketTestkit;
import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.BrowserLikeWicketTester;
import dev.sivalabs.helpdesk.categories.boundary.CategoriesPage;
import dev.sivalabs.helpdesk.categories.boundary.CategoryFormPage;
import dev.sivalabs.helpdesk.categories.control.CategoryService;
import dev.sivalabs.helpdesk.categories.entity.Category;
import java.util.List;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.jdbc.Sql;

/**
 * The category pages as the administrator uses them, in the whole application: what the pages show and what their
 * forms do. The rules behind them are the requirements in {@link CategoriesTests}.
 *
 * <p>Every test starts with the seeded categories, all active, and with the administrator signed in.
 */
@Sql("/test-data.sql")
@WithUserDetails(value = "admin@gmail.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
class CategoriesPageTests extends BaseIT {
    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    CategoryService categories;

    WicketTester tester;
    WicketTestkit page;

    @BeforeEach
    void openABrowser() {
        tester = new BrowserLikeWicketTester(applicationContext);
        page = WicketTestkit.of(tester);
    }

    @AfterEach
    void closeTheBrowser() {
        tester.destroy();
    }

    @Test
    void givenAnInactiveCategory_whenTheAdminOpensTheCategoriesPage_thenEveryCategoryIsListedWithItsStatus() {
        // given
        deactivate("Electrical");

        // when
        tester.startPage(CategoriesPage.class);

        // then
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name             | status   |
                | Carpentry        | Active   |
                | Electrical       | Inactive |
                | Gardening        | Active   |
                | Housekeeping     | Active   |
                | Lift Maintenance | Active   |
                | Plumbing         | Active   |
                | Security         | Active   |
                """);
    }

    @Test
    void givenTheAddCategoryForm_whenTheAdminSubmitsANewCategory_thenItIsListedWithAConfirmation() {
        // given
        tester.startPage(CategoryFormPage.class);

        // when
        page.form("form")
                .set(byLabel("Name"), "Pest Control")
                .set(byLabel("Description"), "Termites and rodents")
                .submit("save");

        // then
        page.assertSuccess("Category created successfully");
        assertThat(listedNames()).contains("Pest Control");
    }

    @Test
    void givenTheAddCategoryForm_whenTheAdminSubmitsItWithoutAName_thenTheNameFieldSaysItIsRequired() {
        // given
        tester.startPage(CategoryFormPage.class);

        // when
        page.form("form").set(byLabel("Name"), "").submit("save");

        // then
        page.assertFeedbackOn(byLabel("Name"), ERROR, "Name is required");
    }

    @Test
    void givenTheAddCategoryForm_whenTheAdminSubmitsTheNameOfAnExistingCategory_thenTheNameFieldSaysItIsTaken() {
        // given
        tester.startPage(CategoryFormPage.class);

        // when
        page.form("form").set(byLabel("Name"), "plumbing").submit("save");

        // then
        page.assertFeedbackOn(byLabel("Name"), ERROR, "A category with this name already exists");
    }

    @Test
    void givenTheEditFormOfACategory_whenTheAdminRenamesIt_thenItIsListedUnderTheNewNameWithAConfirmation() {
        // given
        openTheEditPageOf(category("Plumbing"));

        // when
        page.form("form").set(byLabel("Name"), "Plumbing and Water").submit("save");

        // then
        page.assertSuccess("Category updated successfully");
        assertThat(listedNames()).contains("Plumbing and Water").doesNotContain("Plumbing");
    }

    @Test
    void givenNoCategoryWithAnId_whenTheAdminOpensItsEditPage_thenThePageIsNotFound() {
        // given
        var unknownId = 9999L;
        tester.setExposeExceptions(false); // answer as the application does, through its exception mapper

        // when
        tester.startPage(CategoryFormPage.class, new PageParameters().set("id", unknownId));

        // then
        assertThat(tester.getLastResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void givenAnActiveCategory_whenTheAdminDeactivatesItInTheList_thenItIsListedAsInactiveWithAConfirmation() {
        // given
        var electrical = category("Electrical");
        tester.startPage(CategoriesPage.class);

        // when
        page.form(locate(Form.class).withId("toggle").inRowOf(electrical)).submit("toggleButton");

        // then
        page.assertSuccess("Category deactivated");
        page.assertRows(locate(ListView.class).withId("rows"), """
                | name             | status   |
                | Carpentry        | Active   |
                | Electrical       | Inactive |
                | Gardening        | Active   |
                | Housekeeping     | Active   |
                | Lift Maintenance | Active   |
                | Plumbing         | Active   |
                | Security         | Active   |
                """);
    }

    // The vocabulary the tests above are written in

    Category category(String name) {
        return categories.findAllCategories().stream()
                .filter(category -> category.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No category named " + name));
    }

    void deactivate(String name) {
        categories.setActive(category(name).id(), false);
    }

    void openTheEditPageOf(Category category) {
        tester.startPage(CategoryFormPage.class, new PageParameters().set("id", category.id()));
    }

    /** The names in the list the page shows, in its order. */
    List<String> listedNames() {
        return page.all(locate(Label.class).withId("name")).stream()
                .map(Label::getDefaultModelObjectAsString)
                .toList();
    }
}
