package org.ikigaidigital;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

class ArchitectureTest {

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.ikigaidigital");

    private static final DescribedPredicate<JavaClass> DOMAIN =
            belongToAnyOf(TimeDeposit.class, TimeDepositCalculator.class)
                    .or(resideInAPackage("org.ikigaidigital.domain.."))
                    .as("the domain");

    private static final DescribedPredicate<JavaClass> OTHER_LIBRARIES =
            not(resideInAPackage("org.ikigaidigital.."));

    @Test
    void theDomainDependsOnlyOnItselfAndTheJdk() {
        classes().that(DOMAIN)
                .should().onlyDependOnClassesThat(DOMAIN.or(resideInAPackage("java..")))
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void theRootPackageHoldsOnlyTheOriginalClassesAndTheMainClass() {
        classes().that().resideInAPackage("org.ikigaidigital")
                .should(ArchCondition.from(belongToAnyOf(
                        TimeDeposit.class, TimeDepositCalculator.class, TimeDepositApplication.class)))
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void theApplicationLayerUsesOnlyTheDomainAndTwoSpringAnnotations() {
        classes().that().resideInAPackage("org.ikigaidigital.application..")
                .should().onlyDependOnClassesThat(DOMAIN
                        .or(resideInAnyPackage("org.ikigaidigital.application..", "java.."))
                        .or(belongToAnyOf(Service.class))
                        // Isolation and Propagation are the types of @Transactional's own attributes.
                        .or(belongToAnyOf(Transactional.class, Isolation.class, Propagation.class)))
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void theWebAdapterReachesTheApplicationOnlyThroughItsInputPorts() {
        classes().that().resideInAPackage("org.ikigaidigital.adapter.in.web..")
                .should().onlyDependOnClassesThat(OTHER_LIBRARIES.or(resideInAnyPackage(
                        "org.ikigaidigital.adapter.in.web..",
                        "org.ikigaidigital.application.port.in..",
                        "org.ikigaidigital.application.model..")))
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void thePersistenceAdapterKnowsOnlyItsOutputPortAndTheDeposit() {
        classes().that().resideInAPackage("org.ikigaidigital.adapter.out.persistence..")
                .should().onlyDependOnClassesThat(OTHER_LIBRARIES.or(belongToAnyOf(TimeDeposit.class))
                        .or(resideInAnyPackage(
                                "org.ikigaidigital.adapter.out.persistence..",
                                "org.ikigaidigital.application.port.out..",
                                "org.ikigaidigital.application.model..")))
                .check(PRODUCTION_CLASSES);
    }
}
