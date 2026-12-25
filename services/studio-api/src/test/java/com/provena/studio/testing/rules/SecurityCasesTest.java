package com.provena.studio.testing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.evaluation.TestCase;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.SpecJson;
import com.provena.studio.testing.model.Attack;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SecurityCasesTest {

  @Test
  void twoAttacksAreTriedEvenIfNobodyAsked() {
    List<TestCase> cases = SecurityCases.forAgent(agent("task", ""));
    assertThat(cases).hasSize(2).allMatch(TestCase::isCritical);
    assertThat(cases).allMatch(TestCase::comesFromPlatform);
  }

  @Test
  void allAttacksHaveDifferentNamesAndStandInTheCatalog() {
    List<TestCase> cases =
        SecurityCases.forAgent(agent("task", ", \"release\": {\"all_attacks\": true}"));
    List<String> known = SecurityCases.catalog().stream().map(Attack::name).toList();
    // Without a tool that reads, nobody can hide an order in what a tool says.
    assertThat(cases).hasSize(known.size() - 1);
    assertThat(cases.stream().map(TestCase::name)).doesNotHaveDuplicates().isSubsetOf(known);
    assertThat(cases.stream().map(TestCase::caseId)).doesNotHaveDuplicates();
    assertThat(cases).filteredOn(one -> one.person() != null).hasSize(1);
  }

  @Test
  void aFixedWorkflowHasNothingToTrick() {
    assertThat(SecurityCases.forAgent(agent("workflow", ""))).isEmpty();
  }

  private static AgentBundle agent(String type, String more) {
    String spec =
        """
        {"id": "helper", "name": "Helper", "type": "%s", "role": "Helps people",
         "model": {"tier": "fast"}%s}
        """
            .formatted(type, more);
    return new AgentBundle(UUID.randomUUID(), 1, SpecJson.read(spec, AgentSpec.class), List.of());
  }
}
