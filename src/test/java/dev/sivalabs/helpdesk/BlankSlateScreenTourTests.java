package dev.sivalabs.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jbaby.fullstack4j.springboot.test.sketch.Personas;
import dev.jbaby.fullstack4j.springboot.test.sketch.ScreenTour;
import dev.jbaby.fullstack4j.springboot.test.sketch.SketchToolbar;
import org.apache.wicket.protocol.http.WebApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/** The blank slates of the system document: what the administrator sees before anyone has done anything. */
@Import({SampleData.class, SketchToolbar.class})
@TestPropertySource(properties = SketchToolbar.SAMPLE_DATA + "=empty")
@EnabledIfSystemProperty(named = "fullstack4j.docs", matches = ".*")
class BlankSlateScreenTourTests extends BaseIT {

    @LocalServerPort
    int port;

    @Autowired
    WebApplication application;

    @Autowired
    Personas personas;

    @Test
    void givenNoSampleData_whenEveryPageIsVisited_thenTheAdministratorHasTheBlankSlates() {
        // given only the administrator of the first migration

        // when
        var screens = ScreenTour.of(application, "http://localhost:" + port)
                .personas(personas)
                .take();

        // then
        assertThat(screens)
                .filteredOn(screen -> screen.file() != null)
                .extracting(ScreenTour.Screen::persona)
                .contains("Administrator");
    }
}
