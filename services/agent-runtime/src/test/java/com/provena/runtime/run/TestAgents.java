package com.provena.runtime.run;

import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.Autonomy;
import com.provena.spec.FixedStep;
import com.provena.spec.Guardrails;
import com.provena.spec.Limits;
import com.provena.spec.ModelChoice;
import com.provena.spec.ModelTier;
import com.provena.spec.Money;
import com.provena.spec.SpecJson;
import com.provena.spec.SpendLimit;
import com.provena.spec.TeamMember;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Small agents for tests. */
public final class TestAgents {

  private TestAgents() {}

  public static AgentSpec spec(
      AgentType type, List<FixedStep> steps, @Nullable Guardrails guardrails) {
    ToolGrant pay =
        new ToolGrant(
            "payments.schedule",
            Autonomy.ACT,
            "role:manager",
            new SpendLimit("amount", new BigDecimal(5000), new BigDecimal(50000), "INR"),
            List.of());
    ToolGrant read = new ToolGrant("invoices.get", Autonomy.ACT, null, null, List.of());
    return new AgentSpec(
        "payer",
        "Payer",
        type,
        "Pays invoices",
        new ModelChoice(ModelTier.FAST, null),
        null,
        List.of(read, pay),
        guardrails,
        new Limits(6, 10, 50_000, new Money(BigDecimal.TEN, "INR")),
        null,
        null,
        type == AgentType.TEAM || type == AgentType.WORKFLOW
            ? List.of(new TeamMember("helper", "Helps", List.of("invoices.get"), null))
            : null,
        steps,
        null,
        null,
        null,
        null);
  }

  /** Reads the steps of a workflow as they stand in a spec. */
  public static AgentSpec workflow(String steps) {
    FixedStep[] all = SpecJson.MAPPER.readValue(steps, FixedStep[].class);
    return spec(AgentType.WORKFLOW, List.of(all), null);
  }

  public static AgentBundle bundle(UUID agentId, AgentSpec spec) {
    Map<String, Object> schema = Map.of("type", "object");
    return new AgentBundle(
        agentId,
        1,
        spec,
        List.of(
            new ToolDescription("invoices.get", "Reads", schema, ToolRisk.READ, true),
            new ToolDescription("payments.schedule", "Pays", schema, ToolRisk.MONEY, false)));
  }
}
