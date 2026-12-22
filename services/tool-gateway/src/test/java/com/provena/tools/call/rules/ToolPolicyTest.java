package com.provena.tools.call.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.Autonomy;
import com.provena.spec.RecordCheck;
import com.provena.spec.RunMode;
import com.provena.spec.SpendLimit;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.model.Decision;
import com.provena.tools.call.model.PolicyFacts;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ToolPolicyTest {

  private static final SpendLimit LIMIT =
      new SpendLimit("amount", new BigDecimal("5000"), new BigDecimal("50000"), "INR");
  private static final RecordCheck CHECK =
      new RecordCheck("amount", RecordCheck.Rule.AT_MOST, "orders.get#amount_paid");

  @Test
  void aSmallConfirmedRefundIsAllowed() {
    assertThat(decide(3200, 3200).kind()).isEqualTo(Decision.Kind.ALLOW);
    assertThat(decide(5000, 9000).kind()).isEqualTo(Decision.Kind.ALLOW);
  }

  @Test
  void anAmountAboveTheLimitNeedsAPerson() {
    Decision decision = decide(5001, 9000);
    assertThat(decision.kind()).isEqualTo(Decision.Kind.ASK_PERSON);
    assertThat(decision.reason()).contains("above the limit of 5000 INR");
  }

  @Test
  void anAmountThatDoesNotMatchTheRecordNeedsAPerson() {
    assertThat(decide(3200, 3000).reason()).contains("orders.get#amount_paid says 3000");
  }

  @Test
  void aRecordThatCannotBeReadIsNeverConfirmed() {
    assertThat(
            decide(facts(3200, Map.of(), RunMode.LIVE, grant(Autonomy.ACT, List.of(CHECK)))).kind())
        .isEqualTo(Decision.Kind.ASK_PERSON);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -100})
  void anAmountOfZeroOrLessIsRefused(int amount) {
    assertThat(decide(amount, 3200).kind()).isEqualTo(Decision.Kind.DENY);
  }

  @Test
  void suggestModeAlwaysAsks() {
    PolicyFacts facts =
        facts(1, Map.of(CHECK.record(), 1), RunMode.SUGGEST, grant(Autonomy.ACT, List.of(CHECK)));
    assertThat(decide(facts).kind()).isEqualTo(Decision.Kind.ASK_PERSON);
  }

  @Test
  void outsideTextWithNothingToConfirmItNeedsAPerson() {
    assertThat(decide(facts(1, Map.of(), RunMode.LIVE, grant(Autonomy.ACT, List.of()))).reason())
        .contains("text from outside");
  }

  @Test
  void aPersonWithoutTheRoleCannotUseTheToolThroughAnAgent() {
    PolicyFacts facts =
        new PolicyFacts(
            grant(Autonomy.ACT, List.of()),
            ToolRisk.READ,
            "finance",
            RunMode.LIVE,
            Map.of(),
            Map.of(),
            Set.of("builder"),
            true,
            false);
    assertThat(decide(facts).kind()).isEqualTo(Decision.Kind.DENY);
  }

  private static Decision decide(int amount, int paid) {
    return decide(
        facts(
            amount,
            Map.of(CHECK.record(), paid),
            RunMode.LIVE,
            grant(Autonomy.ACT, List.of(CHECK))));
  }

  private static Decision decide(PolicyFacts facts) {
    return ToolPolicy.decide(facts);
  }

  private static ToolGrant grant(Autonomy autonomy, List<RecordCheck> checks) {
    return new ToolGrant("refunds.create", autonomy, "role:manager", LIMIT, checks);
  }

  private static PolicyFacts facts(
      int amount, Map<String, Object> records, RunMode mode, ToolGrant grant) {
    return new PolicyFacts(
        grant,
        ToolRisk.MONEY,
        null,
        mode,
        Map.of("amount", amount),
        records,
        Set.of(),
        false,
        true);
  }
}
