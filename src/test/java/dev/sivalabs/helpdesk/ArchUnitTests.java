package dev.sivalabs.helpdesk;

import static com.tngtech.archunit.core.domain.JavaModifier.*;

import com.enofex.taikai.Taikai;
import com.enofex.taikai.checks.RequiredFilesCheck;
import com.enofex.taikai.core.ClassCriteria;
import com.enofex.taikai.exports.MetricsMarkdownExport;
import com.enofex.taikai.java.ImportsConfigurer;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

@Order(1)
class ArchUnitTests {
    private static final String BASE_PACKAGE = ArchUnitTests.class.getPackageName();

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
                        .repositories(repositories -> repositories.namesShouldEndWithRepository())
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
}
