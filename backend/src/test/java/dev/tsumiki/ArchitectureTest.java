package dev.tsumiki;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import org.springframework.data.repository.Repository;

/** Module boundaries from docs/architecture.md. Do not weaken these rules. */
@AnalyzeClasses(packages = "dev.tsumiki", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final DescribedPredicate<JavaClass> ENTITY_OR_REPOSITORY =
            DescribedPredicate.describe("entities or repositories",
                    c -> c.isAnnotatedWith(Entity.class) || c.isAssignableTo(Repository.class));

    @ArchTest
    static final ArchRule adaptersDoNotTouchEntitiesOrRepositories = noClasses()
            .that().resideInAnyPackage("..web..", "..mcp..")
            .should().dependOnClassesThat(ENTITY_OR_REPOSITORY)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nothingOutsideMcpDependsOnMcp = noClasses()
            .that().resideOutsideOfPackage("dev.tsumiki.mcp..")
            .should().dependOnClassesThat().resideInAPackage("dev.tsumiki.mcp..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule onlyTheMcpAdapterUsesTheMcpSdk = noClasses()
            .that().resideOutsideOfPackage("dev.tsumiki.mcp.adapter..")
            .should().dependOnClassesThat().resideInAPackage("io.modelcontextprotocol..");

    @ArchTest
    static final ArchRule featuresDoNotDependOnAdapters = noClasses()
            .that().resideInAnyPackage("dev.tsumiki.common..", "dev.tsumiki.user..", "dev.tsumiki.auth..",
                    "dev.tsumiki.project..", "dev.tsumiki.ticket..", "dev.tsumiki.sprint..", "dev.tsumiki.github..")
            .should().dependOnClassesThat().resideInAnyPackage("dev.tsumiki.web..", "dev.tsumiki.mcp..")
            .allowEmptyShould(true);

    /** GitHub uses the core features; only the web adapter uses GitHub. */
    @ArchTest
    static final ArchRule onlyTheWebAdapterDependsOnGithub = noClasses()
            .that().resideOutsideOfPackages("dev.tsumiki.github..", "dev.tsumiki.web..")
            .should().dependOnClassesThat().resideInAPackage("dev.tsumiki.github..");

    @ArchTest
    static final ArchRule entitiesAndRepositoriesStayInTheirFeature = noClasses()
            .should(accessEntitiesOrRepositoriesOfAnotherFeature())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entitiesAndRepositoriesArePackagePrivate = classes()
            .that(ENTITY_OR_REPOSITORY)
            .should().notBePublic();

    private static ArchCondition<JavaClass> accessEntitiesOrRepositoriesOfAnotherFeature() {
        return new ArchCondition<>("depend on entities or repositories of another feature") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                origin.getDirectDependenciesFromSelf().stream()
                        .filter(d -> ENTITY_OR_REPOSITORY.test(d.getTargetClass()))
                        // framework supertypes such as JpaRepository belong to no feature
                        .filter(d -> d.getTargetClass().getPackageName().startsWith("dev.tsumiki."))
                        .filter(d -> !feature(d.getTargetClass()).equals(feature(origin)))
                        .forEach(d -> events.add(SimpleConditionEvent.satisfied(d, d.getDescription())));
            }
        };
    }

    /** The first package segment below {@code dev.tsumiki}, e.g. {@code ticket}. */
    private static String feature(JavaClass javaClass) {
        String relative = javaClass.getPackageName().replaceFirst("^dev\\.tsumiki\\.?", "");
        int dot = relative.indexOf('.');
        return dot < 0 ? relative : relative.substring(0, dot);
    }
}
