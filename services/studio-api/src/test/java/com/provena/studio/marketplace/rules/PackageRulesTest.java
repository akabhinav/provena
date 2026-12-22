package com.provena.studio.marketplace.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.AgentSpec;
import com.provena.spec.Autonomy;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import com.provena.spec.SpecSchema;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolRisk;
import com.provena.studio.agent.service.TemplateService;
import com.provena.studio.marketplace.model.PackageContent;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.JsonNode;

class PackageRulesTest {

  @Test
  void anInstalledAgentAsksAPersonFirstWhateverItsMakerAllowed() throws IOException {
    TemplateService templates = new TemplateService(new PathMatchingResourcePatternResolver());
    AgentSpec spec =
        SpecJson.MAPPER.treeToValue(templates.require("invoice-checker").spec(), AgentSpec.class);
    ToolDescription pay =
        new ToolDescription("payments.schedule", "Pays", Map.of(), ToolRisk.MONEY, false);

    JsonNode draft = PackageRules.firstDraft(new PackageContent(spec, List.of(pay), List.of()));

    assertThat(SpecSchema.problemsIn(draft)).isEmpty();
    AgentSpec installed = SpecJson.MAPPER.treeToValue(draft, AgentSpec.class);
    assertThat(installed.grantFor("payments.schedule").orElseThrow().autonomy())
        .isEqualTo(Autonomy.ASK_FIRST);
    assertThat(installed.grantFor("invoices.get").orElseThrow().autonomy()).isEqualTo(Autonomy.ACT);
    assertThat(installed.rollout().startIn()).isEqualTo(RunMode.SUGGEST);
  }
}
