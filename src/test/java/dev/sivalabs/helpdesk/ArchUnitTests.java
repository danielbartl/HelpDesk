package dev.sivalabs.helpdesk;

import static com.tngtech.archunit.core.domain.JavaModifier.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.enofex.taikai.Taikai;
import com.enofex.taikai.checks.RequiredFilesCheck;
import com.enofex.taikai.core.ClassCriteria;
import com.enofex.taikai.exports.MetricsMarkdownExport;
import com.enofex.taikai.java.ImportsConfigurer;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;

@Order(1)
class ArchUnitTests {
    private static final String BASE_PACKAGE = ArchUnitTests.class.getPackageName();
    private static JavaClasses importedClasses;

    @BeforeAll
    static void setup() {
        importedClasses = new ClassFileImporter().importPackages(BASE_PACKAGE);
    }

    private Taikai taikai() {
        return Taikai.builder()
                .namespace(BASE_PACKAGE)
                .java(java -> java.noUsageOfDeprecatedAPIs()
                        .methodsShouldNotDeclareGenericExceptions()
                        .utilityClassesShouldBeFinalAndHavePrivateConstructor()
                        .imports(ImportsConfigurer::shouldHaveNoCycles)
                        .naming(naming -> naming.fieldsShouldNotMatch(".*(List|Set|Map)$")
                                .constantsShouldFollowConventions()
                                .interfacesShouldNotHavePrefixI()))
                .logging(logging ->
                        logging.loggersShouldFollowConventions(Logger.class, "LOG", List.of(PRIVATE, STATIC, FINAL)))
                .test(test -> test.junit(
                        junit -> junit.classesShouldBePackagePrivate(ClassCriteria.simpleNameMatching(".*Test(s)"))
                                .classesShouldNotBeAnnotatedWithDisabled()
                                .methodsShouldNotBeAnnotatedWithDisabled()))
                .jpa(jpa -> jpa.entities(entities -> entities.idsShouldNotBeOfType(ClassCriteria.type(UUID.class))
                        .shouldHaveFieldAnnotatedWithVersion()
                        .fieldsShouldNotBeOfType(ClassCriteria.type(Date.class)
                                .or(ClassCriteria.assignableTo(Date.class))
                                .or(ClassCriteria.type(Calendar.class))
                                .or(ClassCriteria.assignableTo(Calendar.class)))
                        .namesShouldMatch(".+Entity")))
                .spring(spring -> spring.noAutowiredFields()
                        .noSelfInvocationOfProxiedMethods()
                        .boot(boot -> boot.applicationClassShouldResideInPackage(BASE_PACKAGE))
                        .configurations(c -> c.namesShouldMatch(".+Config"))
                        .controllers(controllers -> controllers
                                // .shouldBeAnnotatedWithRestController()
                                .namesShouldEndWithController()
                                .shouldNotDependOnOtherControllers()
                                .shouldBePackagePrivate())
                        .services(services -> services.shouldBeAnnotatedWithService()
                                .shouldNotDependOnControllers()
                                .namesShouldEndWithService())
                        .repositories(repositories ->
                                repositories.shouldNotDependOnServices().namesShouldEndWithRepository())
                        .transactional(transactional -> transactional
                                .methodsShouldBePublic()
                                .shouldNotBeSelfInvoked()
                                .shouldNotBeUsedInControllers()))
                .discoverExports(exports -> exports.configure(
                        MetricsMarkdownExport.class, MetricsMarkdownExport.file("target/taikai/metrics/METRICS.md")))
                .discoverChecks(checks -> checks.configure(
                        RequiredFilesCheck.class, RequiredFilesCheck.files("README.md", "AGENTS.md", "renovate.json")))
                .build();
    }

    @Test
    void shouldFollowArchitectureRules() {
        taikai().checkAll();
    }

    @Test
    void exportTaikaiMetrics() {
        taikai().export();
    }

    // Services are public (accessible to inbound handlers in the same module),
    // but must only be accessed from within their own module — other modules must go through *API facades.
    @Test
    void servicesShouldNotBeUsedFromOtherModules() {
        classes()
                .that()
                .areAnnotatedWith(Service.class)
                .should(new ArchCondition<>("only be accessed from same module") {
                    @Override
                    public void check(JavaClass service, ConditionEvents events) {
                        String serviceModule = moduleOf(service);
                        for (Dependency dependency : service.getDirectDependenciesToSelf()) {
                            JavaClass origin = dependency.getOriginClass();
                            String originModule = moduleOf(origin);
                            if (!serviceModule.equals(originModule)) {
                                String message =
                                        origin.getName() + " accesses " + service.getName() + " from another module";
                                events.add(SimpleConditionEvent.violated(dependency, message));
                            }
                        }
                    }
                })
                .check(importedClasses);
    }

    // Outside a BCE slice, entities and repositories stay package-private: only their own module's service sees them.
    // In a BCE slice they live in `entity` and the slice's `control` uses them, so they are public there and
    // Spring Modulith keeps other slices out, because only `boundary` is a named interface.
    @Test
    void entitiesAndRepositoriesArePackagePrivateOutsideBceSlices() {
        classes()
                .that()
                .areAnnotatedWith(Entity.class)
                .or()
                .areAssignableTo(Repository.class)
                .and()
                .resideOutsideOfPackage("..entity")
                .should()
                .notBePublic()
                .check(importedClasses);
    }

    // BCE (https://bce.design): a slice with a `boundary` package keeps everything in `boundary`, `control` and
    // `entity`, and its dependencies point one way: boundary -> control -> entity. Other slices may use `boundary`
    // only,
    // which Spring Modulith enforces through the named interface (see ModularityTests).
    @Test
    void bceSlicesKeepTheirLayersAndDirection() {
        var mainClasses = new ClassFileImporter()
                .withImportOption(new DoNotIncludeTests())
                .importPackages(BASE_PACKAGE);
        var bceSlices = mainClasses.stream()
                .filter(c -> layerOf(c).equals("boundary"))
                .map(ArchUnitTests::moduleOf)
                .collect(Collectors.toSet());
        classes()
                .that(new DescribedPredicate<>("belong to a BCE slice") {
                    @Override
                    public boolean test(JavaClass c) {
                        return isInModule(c)
                                && !c.getSimpleName().equals("package-info")
                                && bceSlices.contains(moduleOf(c));
                    }
                })
                .should(new ArchCondition<>("reside in boundary, control or entity and depend only downwards") {
                    @Override
                    public void check(JavaClass clazz, ConditionEvents events) {
                        String layer = layerOf(clazz);
                        if (!List.of("boundary", "control", "entity").contains(layer)) {
                            events.add(SimpleConditionEvent.violated(
                                    clazz, clazz.getName() + " is outside boundary, control and entity"));
                            return;
                        }
                        for (Dependency dependency : clazz.getDirectDependenciesFromSelf()) {
                            JavaClass target = dependency.getTargetClass();
                            if (!isInModule(target) || !moduleOf(target).equals(moduleOf(clazz))) {
                                continue;
                            }
                            if (rank(layerOf(target)) < rank(layer)) {
                                events.add(SimpleConditionEvent.violated(
                                        dependency,
                                        clazz.getName() + " (" + layer + ") depends on " + target.getName() + " ("
                                                + layerOf(target) + ")"));
                            }
                        }
                    }
                })
                .allowEmptyShould(true)
                .check(mainClasses);
    }

    private static int rank(String layer) {
        return switch (layer) {
            case "boundary" -> 0;
            case "control" -> 1;
            case "entity" -> 2;
            default -> -1;
        };
    }

    private static boolean isInModule(JavaClass clazz) {
        return clazz.getPackageName().startsWith(BASE_PACKAGE + ".");
    }

    /** The package right below the module, e.g. {@code boundary}; empty for the module's base package. */
    private static String layerOf(JavaClass clazz) {
        if (!isInModule(clazz)) {
            return "";
        }
        String[] parts = clazz.getPackageName().split("\\.");
        int depth = BASE_PACKAGE.split("\\.").length;
        return parts.length > depth + 1 ? parts[depth + 1] : "";
    }

    private static String moduleOf(JavaClass clazz) {
        String pkg = clazz.getPackageName();
        String[] parts = pkg.split("\\.");
        return parts[BASE_PACKAGE.split("\\.").length];
    }
}
