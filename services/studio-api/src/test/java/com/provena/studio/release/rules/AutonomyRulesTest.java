package com.provena.studio.release.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.run.SuggestionStats;
import com.provena.spec.AgentSpec;
import com.provena.spec.SpecJson;
import com.provena.studio.release.model.AutonomyOffer;
import java.util.List;
import org.junit.jupiter.api.Test;

class AutonomyRulesTest {

  private static final AgentSpec SPEC =
      SpecJson.read(
          """
          {"id":"a","name":"A","type":"task","role":"r","model":{"tier":"fast"},
           "tools":[{"name":"x.read","autonomy":"act"},{"name":"x.pay","autonomy":"ask_first"}],
           "limits":{"steps":5,"minutes":5,"tokens":5000,"cost":{"amount":1,"currency":"INR"}}}
          """,
          AgentSpec.class);

  @Test
  void freedomIsOfferedOnlyAfterEnoughAcceptedSuggestions() {
    assertThat(offers(20, 0))
        .singleElement()
        .satisfies(offer -> {
          assertThat(offer.changes().getFirst().path()).isEqualTo("/tools/1/autonomy");
        });
    assertThat(offers(19, 0)).isEmpty();
    assertThat(offers(20, 2)).isEmpty();
  }

  private static List<AutonomyOffer> offers(int accepted, int rejected) {
    return AutonomyRules.offers(SPEC, List.of(new SuggestionStats("x.pay", accepted, 0, rejected)));
  }
}
