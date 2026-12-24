package vn.songtu.clinic.bootstrap;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Chiều phụ thuộc của kiến trúc lục giác (ADR-0001). Kiểm thử này đỏ thì sửa mã, không sửa luật. */
@AnalyzeClasses(packages = "vn.songtu.clinic", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "vn.songtu.clinic.";

    @ArchTest
    static final ArchRule domainUsesOnlyJdk = classes().that().resideInAPackage(ROOT + "domain..")
        .should().onlyDependOnClassesThat().resideInAnyPackage(ROOT + "domain..", "java..");

    @ArchTest
    static final ArchRule applicationUsesOnlyDomainAndJdk = classes().that().resideInAPackage(ROOT + "application..")
        .should().onlyDependOnClassesThat().resideInAnyPackage(ROOT + "application..", ROOT + "domain..", "java..");

    @ArchTest
    static final ArchRule adaptersDoNotKnowEachOther = noClasses().that().resideInAPackage(ROOT + "web..")
        .should().dependOnClassesThat().resideInAnyPackage(ROOT + "persistence..", ROOT + "infra..", ROOT + "bootstrap..");

    @ArchTest
    static final ArchRule persistenceIsAnAdapter = noClasses().that().resideInAPackage(ROOT + "persistence..")
        .should().dependOnClassesThat().resideInAnyPackage(ROOT + "web..", ROOT + "infra..", ROOT + "bootstrap..");

    @ArchTest
    static final ArchRule outPortsAreInterfaces = classes().that().resideInAPackage(ROOT + "application..out")
        .and().areTopLevelClasses().should().beInterfaces().orShould().beRecords();
}
