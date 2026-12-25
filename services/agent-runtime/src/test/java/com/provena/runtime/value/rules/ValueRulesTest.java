package com.provena.runtime.value.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.runtime.value.model.Saved;
import com.provena.runtime.value.model.WorkByHand;
import com.provena.runtime.value.model.WorkDone;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ValueRulesTest {

  private static final WorkByHand BY_HAND =
      new WorkByHand(new BigDecimal("15"), new BigDecimal("2"), new BigDecimal("600"), "INR");

  @Test
  void theTimeOfApprovalsAndTheCostOfModelsAreTakenOff() {
    // 40 cases are 600 minutes, and 30 approvals took 60 of them back.
    Saved saved = ValueRules.savedBy(work(40, 30, "150.50"), BY_HAND);

    assertThat(saved.hours()).isEqualByComparingTo("9.0");
    assertThat(saved.money()).isEqualByComparingTo("5249.50");
  }

  @Test
  void anAgentThatOnlyMakesWorkHasSavedLessThanNothing() {
    Saved saved = ValueRules.savedBy(work(0, 30, "10"), BY_HAND);

    assertThat(saved.hours()).isEqualByComparingTo("-1.0");
    assertThat(saved.money()).isEqualByComparingTo("-610.00");
  }

  private static WorkDone work(int cases, int approvals, String cost) {
    return new WorkDone(
        UUID.randomUUID(), "Invoice checker", cases, 0, approvals, new BigDecimal(cost), "INR");
  }
}
