package com.provena.studio.agent.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.SpecSchema;
import com.provena.spec.design.DesignFacts;
import com.provena.spec.design.DesignProblem;
import com.provena.spec.design.DesignRules;
import com.provena.studio.agent.model.Domain;
import com.provena.studio.agent.model.Template;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class TemplateServiceTest {

  private static final Set<String> STEP_RULES =
      Set.of("broken-step", "step-loop", "unreachable-step", "unknown-value", "missing-part");

  @Test
  void everyTemplateHasTheRightShapeAndTestCases() throws IOException {
    TemplateService service = new TemplateService(new PathMatchingResourcePatternResolver());
    assertThat(service.list()).hasSizeGreaterThanOrEqualTo(5);
    for (Template template : service.list()) {
      assertThat(SpecSchema.problemsIn(template.spec())).as(template.id()).isEmpty();
      assertThat(template.tests()).as(template.id()).isNotEmpty();
    }
  }

  @Test
  void everyDomainHasAtLeastTwoTemplates() throws IOException {
    TemplateService service = new TemplateService(new PathMatchingResourcePatternResolver());
    Map<Domain, Long> perDomain =
        service.list().stream()
            .collect(Collectors.groupingBy(Template::domain, Collectors.counting()));
    assertThat(perDomain).containsOnlyKeys(Domain.values());
    assertThat(perDomain.values()).allMatch(count -> count >= 2);
  }

  @Test
  void theStepsOfEveryTemplateFitTogether() throws IOException {
    TemplateService service = new TemplateService(new PathMatchingResourcePatternResolver());
    for (Template template : service.list()) {
      List<String> stepProblems =
          DesignRules.check(
                  CheckDesignService.read(template.spec()),
                  new DesignFacts(Map.of(), Set.of(), Map.of()))
              .stream()
              .filter(problem -> STEP_RULES.contains(problem.rule()))
              .map(DesignProblem::message)
              .toList();
      assertThat(stepProblems).as(template.id()).isEmpty();
    }
  }
}
