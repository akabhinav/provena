package com.provena.studio.release.rules;

import com.provena.contract.run.SuggestionStats;
import com.provena.spec.AgentSpec;
import com.provena.spec.Autonomy;
import com.provena.spec.SpecChange;
import com.provena.spec.ToolGrant;
import com.provena.studio.release.model.AutonomyOffer;
import java.util.List;
import java.util.Optional;

/** Decides when an agent has earned more freedom. A person still has to say yes. */
public final class AutonomyRules {

  private static final int ENOUGH_DECISIONS = 20;
  private static final double ENOUGH_ACCEPTED = 0.95;

  private AutonomyRules() {}

  public static List<AutonomyOffer> offers(AgentSpec spec, List<SuggestionStats> stats) {
    return stats.stream()
        .filter(AutonomyRules::hasEarnedIt)
        .flatMap(stat -> offer(spec, stat).stream())
        .toList();
  }

  private static boolean hasEarnedIt(SuggestionStats stats) {
    int all = stats.accepted() + stats.changed() + stats.rejected();
    return all >= ENOUGH_DECISIONS && stats.accepted() >= ENOUGH_ACCEPTED * all;
  }

  private static Optional<AutonomyOffer> offer(AgentSpec spec, SuggestionStats stats) {
    for (int index = 0; index < spec.tools().size(); index++) {
      ToolGrant grant = spec.tools().get(index);
      if (grant.name().equals(stats.tool()) && grant.autonomy() != Autonomy.ACT) {
        String message =
            "People accepted %d of the last %d suggestions for %s. It could now do this alone, within its limits."
                .formatted(
                    stats.accepted(),
                    stats.accepted() + stats.changed() + stats.rejected(),
                    stats.tool());
        SpecChange change =
            new SpecChange(SpecChange.Kind.SET, "/tools/" + index + "/autonomy", "act");
        return Optional.of(new AutonomyOffer(stats.tool(), message, List.of(change)));
      }
    }
    return Optional.empty();
  }
}
