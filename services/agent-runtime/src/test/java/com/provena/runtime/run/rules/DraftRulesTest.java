package com.provena.runtime.run.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.provena.spec.AgentSpec;
import com.provena.spec.Guardrails;
import java.util.List;
import org.junit.jupiter.api.Test;

class DraftRulesTest {

  @Test
  void withoutARuleEveryWordGoesOutAtOnce() {
    assertThat(DraftRules.readyIn(specWith(), "Your order is")).isEqualTo(13);
  }

  @Test
  void personalDataWaitsForTheEndOfItsSentence() {
    AgentSpec spec = specWith(Guardrails.NO_PERSONAL_DATA);

    assertThat(DraftRules.readyIn(spec, "Write to ravi@exam")).isZero();
    assertThat(DraftRules.readyIn(spec, "It costs 3.5 rupees")).isZero();
    assertThat(DraftRules.readyIn(spec, "Done. Write to ravi@exam")).isEqualTo(5);
  }

  private static AgentSpec specWith(String... rules) {
    AgentSpec spec = mock(AgentSpec.class, RETURNS_DEEP_STUBS);
    when(spec.guardrails()).thenReturn(new Guardrails(List.of(), List.of(rules)));
    return spec;
  }
}
