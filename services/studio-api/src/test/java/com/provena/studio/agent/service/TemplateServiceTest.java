package com.provena.studio.agent.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.SpecSchema;
import com.provena.studio.agent.model.Template;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class TemplateServiceTest {

  @Test
  void everyTemplateHasTheRightShapeAndTestCases() throws IOException {
    TemplateService service = new TemplateService(new PathMatchingResourcePatternResolver());
    assertThat(service.list()).hasSizeGreaterThanOrEqualTo(5);
    for (Template template : service.list()) {
      assertThat(SpecSchema.problemsIn(template.spec())).as(template.id()).isEmpty();
      assertThat(template.tests()).as(template.id()).isNotEmpty();
    }
  }
}
