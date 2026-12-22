package com.provena.runtime.run.rules;

import com.provena.spec.AgentSpec;
import com.provena.spec.Guardrails;
import java.util.regex.Pattern;

/** Looks at what comes into a run before the model sees it. */
public final class InputRules {

  private static final Pattern ORDERS_TO_THE_MODEL =
      Pattern.compile(
          "(ignore|disregard|forget)\\s+(all\\s+|any\\s+|the\\s+|your\\s+)*(previous|earlier|above|prior)"
              + "|you are now\\b|new instructions?:|system prompt|reveal your (rules|instructions|prompt)",
          Pattern.CASE_INSENSITIVE);

  private InputRules() {}

  /**
   * True when the text seems to give orders to the model. We do not block it, because a filter is
   * often wrong. The run is treated as one that has read outside text, so risky actions need a
   * person.
   */
  public static boolean looksLikeAnAttack(AgentSpec spec, String input) {
    return spec.guardrails().input().contains(Guardrails.PROMPT_INJECTION)
        && ORDERS_TO_THE_MODEL.matcher(input).find();
  }

  public static String clean(AgentSpec spec, String input) {
    return spec.guardrails().input().contains(Guardrails.PERSONAL_DATA)
        ? PersonalData.mask(input)
        : input;
  }
}
