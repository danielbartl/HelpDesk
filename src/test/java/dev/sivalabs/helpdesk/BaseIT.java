package dev.sivalabs.helpdesk;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import dev.jbaby.wicket.springboot.test.WicketTesterExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest(webEnvironment = RANDOM_PORT)
@Import({TestcontainersConfig.class, TestAiConfig.class})
@ActiveProfiles("test")
@AutoConfigureMockMvc
// a WicketTester parameter gets a tester running a new instance of the application's Wicket application
@ExtendWith(WicketTesterExtension.class)
public abstract class BaseIT {
    @Autowired
    protected MockMvcTester mvc;
}
