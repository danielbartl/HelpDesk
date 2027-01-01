package dev.sivalabs.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import dev.jbaby.fullstack4j.springboot.test.sketch.Personas;
import dev.jbaby.fullstack4j.springboot.test.sketch.ScreenTour;
import dev.jbaby.fullstack4j.springboot.test.sketch.SketchToolbar;
import org.apache.wicket.protocol.http.WebApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The screenshots of the system document: every page mounted without parameters, as a visitor and as each persona
 * of {@link SampleData}, plus the pages the tour can't find itself. Runs only for
 * {@code ./mvnw verify -Dfullstack4j.docs}.
 */
@Import({SampleData.class, SketchToolbar.class})
@EnabledIfSystemProperty(named = "fullstack4j.docs", matches = ".*")
class ScreenTourTests extends BaseIT {

    @LocalServerPort
    int port;

    @Autowired
    WebApplication application;

    @Autowired
    Personas personas;

    @Autowired
    JdbcClient jdbc;

    @Test
    void givenTheSampleData_whenEveryPageIsVisited_thenEachPersonaHasItsScreenshots() {
        // given the residents, staff members and tickets of SampleData, and the ticket both personas work on
        var ticket = "/tickets/" + firstTicketOf("Resident", "Staff member");
        var staffMember = "/admin/staff/" + idOf("Staff member") + "/edit";
        var resident = "/admin/residents/" + idOf("Resident") + "/edit";
        var category = "/admin/categories/"
                + jdbc.sql("select min(id) from categories").query(Long.class).single() + "/edit";

        // when
        var screens = ScreenTour.of(application, "http://localhost:" + port)
                .personas(personas)
                .stop("Resident", ticket, "A ticket, as its reporter")
                .stop("Staff member", ticket, "A ticket, as its assignee")
                .stop("Administrator", ticket, "A ticket, as the administrator")
                .stop("Administrator", ticket + "/edit", "A ticket's details")
                .stop("Administrator", staffMember, "A staff member")
                .stop("Administrator", resident, "A resident")
                .stop("Administrator", category, "A category")
                .stop(
                        "Resident",
                        "/tickets/new",
                        "A ticket without its details",
                        page -> page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Create Ticket"))
                                .click())
                .take();

        // then
        assertThat(screens)
                .filteredOn(screen -> screen.file() != null)
                .extracting(ScreenTour.Screen::persona)
                .containsAll(
                        personas.all().stream().map(Personas.Persona::label).toList());
        assertThat(screens)
                .filteredOn(screen -> screen.caption() != null)
                .extracting(ScreenTour.Screen::outcome)
                .containsOnly("200");
    }

    @Test
    void givenTheSampleData_whenTheTicketsAreRead_thenNoneIsFromTheFuture() {
        // given SampleData, placed when the application started

        // when
        var fromTheFuture = jdbc.sql("select count(*) from tickets where greatest(created_at, updated_at) > now()")
                .query(Long.class)
                .single();

        // then
        assertThat(fromTheFuture).isZero();
    }

    private long firstTicketOf(String resident, String staffMember) {
        return jdbc.sql("select min(id) from tickets where created_by = ? and assigned_to = ?")
                .params(idOf(resident), idOf(staffMember))
                .query(Long.class)
                .single();
    }

    private long idOf(String persona) {
        var username = personas.all().stream()
                .filter(each -> each.label().equals(persona))
                .findFirst()
                .orElseThrow()
                .username();
        return jdbc.sql("select id from users where email = ?")
                .param(username)
                .query(Long.class)
                .single();
    }
}
