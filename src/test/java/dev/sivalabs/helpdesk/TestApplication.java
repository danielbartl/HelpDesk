package dev.sivalabs.helpdesk;

import dev.jbaby.fullstack4j.springboot.test.sketch.SketchToolbar;
import org.springframework.boot.SpringApplication;

/**
 * HelpDesk on throwaway containers, with {@link SampleData} and the sketch toolbar to sign in as each persona:
 * {@code ./mvnw spring-boot:test-run}. Never the local database of the compose file.
 */
public class TestApplication {

    static void main(String[] args) {
        System.setProperty("spring.docker.compose.enabled", "false");
        SpringApplication.from(Application::main)
                .with(TestcontainersConfig.class, SampleData.class, SketchToolbar.class)
                .run(args);
    }
}
