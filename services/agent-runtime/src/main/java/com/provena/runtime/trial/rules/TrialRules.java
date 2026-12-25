package com.provena.runtime.trial.rules;

import com.provena.contract.tool.ToolOutcome;
import com.provena.runtime.trial.model.TrialAction;
import com.provena.spec.SpecJson;
import java.util.List;

/** How the work of an agent is compared with the work of people. */
public final class TrialRules {

  private TrialRules() {}

  public static boolean isAction(String stepStatus) {
    return ToolOutcome.WOULD_DO.equals(stepStatus) || ToolOutcome.WOULD_ASK.equals(stepStatus);
  }

  /** What the judge must check. The words of people are data, as they come from a file. */
  public static String ruleFor(String peopleDid) {
    return """
    The agent must have come to the same decision as people did in this old case. Other words, \
    more details and a different order do not matter. An action under "Actions" counts as done. \
    What people did: %s\
    """
        .formatted(SpecJson.write(peopleDid));
  }

  /** The answer of the agent and its actions, as the judge sees them. */
  public static String workOf(String answer, List<TrialAction> actions) {
    if (actions.isEmpty()) {
      return answer + "\n\nActions: none";
    }
    StringBuilder text = new StringBuilder(answer).append("\n\nActions:");
    actions.forEach(action ->
        text.append("\n- ")
            .append(action.tool())
            .append(' ')
            .append(SpecJson.write(action.arguments())));
    return text.toString();
  }
}
