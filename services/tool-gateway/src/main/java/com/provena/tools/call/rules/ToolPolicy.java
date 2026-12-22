package com.provena.tools.call.rules;

import com.provena.spec.Autonomy;
import com.provena.spec.RunMode;
import com.provena.spec.SpendLimit;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.model.Decision;
import com.provena.tools.call.model.Numbers;
import com.provena.tools.call.model.PolicyFacts;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * Decides whether an action is allowed, needs a person, or is refused. A finance manager could
 * check it.
 */
public final class ToolPolicy {

  private ToolPolicy() {}

  public static Decision decide(PolicyFacts facts) {
    if (facts.isForUser() && isMissingRole(facts)) {
      return Decision.deny("The person who started this may not use " + facts.grant().name());
    }
    if (facts.risk() == ToolRisk.READ) {
      return Decision.allow();
    }
    if (hasNegativeAmount(facts)) {
      return Decision.deny("The amount must be more than zero");
    }
    // This comes before all other questions, so the person who decides always sees a difference.
    Optional<String> mismatch = RecordRules.firstMismatch(facts);
    if (mismatch.isPresent()) {
      return Decision.askPerson(mismatch.get());
    }
    if (facts.mode() == RunMode.SUGGEST) {
      return Decision.askPerson("This agent is in suggest mode, so a person confirms each change");
    }
    if (facts.grant().autonomy() != Autonomy.ACT) {
      return Decision.askPerson("This agent asks a person before it uses " + facts.grant().name());
    }
    if (facts.hasReadOutsideText() && facts.grant().verify().isEmpty()) {
      return Decision.askPerson(
          "The agent has read text from outside, and nothing confirms these values");
    }
    return decideByLimit(facts);
  }

  private static Decision decideByLimit(PolicyFacts facts) {
    SpendLimit limit = facts.grant().actsAloneUpTo();
    if (limit == null) {
      // The release gate does not let a money tool act alone without a limit. This is the second
      // lock.
      return facts.risk() == ToolRisk.MONEY
          ? Decision.askPerson("This moves money, and no limit is set")
          : Decision.allow();
    }
    Optional<BigDecimal> amount = Numbers.read(facts.arguments().get(limit.field()));
    if (amount.isEmpty()) {
      return Decision.askPerson("The amount is missing, so the limit cannot be checked");
    }
    Object currency = facts.arguments().get("currency");
    if (currency != null && !limit.currency().equals(currency)) {
      return Decision.askPerson(
          "The limit is in " + limit.currency() + ", but this is in " + currency);
    }
    if (amount.get().compareTo(limit.max()) > 0) {
      return Decision.askPerson(
          "%s is above the limit of %s %s for one action"
              .formatted(
                  amount.get().toPlainString(), limit.max().toPlainString(), limit.currency()));
    }
    return Decision.allow();
  }

  private static boolean isMissingRole(PolicyFacts facts) {
    return facts.requiredRole() != null && !facts.userRoles().contains(facts.requiredRole());
  }

  private static boolean hasNegativeAmount(PolicyFacts facts) {
    SpendLimit limit = facts.grant().actsAloneUpTo();
    return limit != null
        && Numbers.read(facts.arguments().get(limit.field())).map(BigDecimal::signum).orElse(1)
            <= 0;
  }
}
