package dev.sivalabs.helpdesk;

import dev.jbaby.fullstack4j.springboot.test.Fullstack4jRules;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

@Order(2)
class ArchitectureTests {

    ApplicationModules modules = ApplicationModules.of(Application.class);

    @Test
    void componentsUseOnlyWhatOthersExpose() {
        // fails on cycles and on any use of a type another component
        // doesn't expose as a named interface, from the root too
        modules.verify();
    }

    @Test
    void followsTheFullstack4jRules() {
        // the BCE shape verify() leaves alone: component names, boundary,
        // control and entity, where transactions and entities live, what
        // pages keep, how events travel, and no @Disabled tests; shell
        // holds the page layout every other boundary uses
        Fullstack4jRules.builder(Application.class, "shell").build().checkAll();
    }

    @Test
    void documentsTheArchitecture() {
        new Documenter(modules).writeDocumentation();
    }
}
