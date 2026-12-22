package com.provena.testing;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.lang.ArchRule;

/** The one path that all Java code follows. Each service checks itself against these rules. */
public final class CodePathRules {

  public static final ArchRule CODE_FOLLOWS_ONE_PATH =
      layeredArchitecture()
          .consideringOnlyDependenciesInLayers()
          .withOptionalLayers(true)
          .layer("Controller")
          .definedBy("..controller..")
          .layer("Workflow")
          .definedBy("..workflow..")
          .layer("Service")
          .definedBy("..service..")
          .layer("Repository")
          .definedBy("..repository..")
          .layer("Client")
          .definedBy("..client..")
          .whereLayer("Controller")
          .mayNotBeAccessedByAnyLayer()
          .whereLayer("Service")
          .mayOnlyBeAccessedByLayers("Controller", "Workflow")
          .whereLayer("Repository")
          .mayOnlyBeAccessedByLayers("Service")
          .whereLayer("Client")
          .mayOnlyBeAccessedByLayers("Service", "Workflow");

  public static final ArchRule RULES_ONLY_DECIDE =
      noClasses()
          .that()
          .resideInAPackage("..rules..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..repository..", "..client..", "org.springframework.jdbc..", "java.net..")
          .allowEmptyShould(true);

  private CodePathRules() {}
}
