package com.provena.runtime.quality.rules;

import com.provena.runtime.quality.model.LiveCheck;
import com.provena.runtime.quality.model.RecentScore;
import java.util.List;

/** Decides when people must know that an agent got worse, and when it is good again. */
public final class AlertRules {

  /** One bad run is chance. This many in a row are a trend. */
  public static final int RUNS_THAT_COUNT = 10;

  private static final int FEWEST_RUNS = 5;

  private AlertRules() {}

  public static List<RecentScore> tooLow(LiveCheck check, List<RecentScore> recent) {
    Double limit = check.alertBelow();
    return limit == null
        ? List.of()
        : recent.stream()
            .filter(score -> score.runs() >= FEWEST_RUNS && score.average() < limit)
            .toList();
  }

  public static List<RecentScore> goodAgain(LiveCheck check, List<RecentScore> recent) {
    Double limit = check.alertBelow();
    return limit == null
        ? List.of()
        : recent.stream()
            .filter(score -> score.runs() >= FEWEST_RUNS && score.average() >= limit)
            .toList();
  }
}
