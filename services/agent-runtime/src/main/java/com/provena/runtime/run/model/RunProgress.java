package com.provena.runtime.run.model;

import com.provena.platform.storage.ContentRef;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * How far a run has come. A new copy is made for each change, so a replay gives the same values.
 */
public record RunProgress(
    List<ContentRef> messages,
    int steps,
    long tokens,
    BigDecimal cost,
    long startedAt,
    long waitedMillis,
    boolean hasReadOutsideText,
    boolean hasRepaired,
    Map<String, Integer> sameCalls) {

  public RunProgress {
    messages = messages == null ? List.of() : List.copyOf(messages);
    sameCalls = sameCalls == null ? Map.of() : Map.copyOf(sameCalls);
  }

  public static RunProgress start(RunSetup setup, long now) {
    return new RunProgress(
        setup.firstMessages(),
        0,
        0,
        BigDecimal.ZERO,
        now,
        0,
        setup.hasOutsideText(),
        false,
        Map.of());
  }

  public RunProgress afterModel(ModelStep step) {
    return new RunProgress(
        plus(messages, step.message()),
        steps + 1,
        tokens + step.usage().totalTokens(),
        cost.add(step.usage().cost()),
        startedAt,
        waitedMillis,
        hasReadOutsideText,
        hasRepaired,
        sameCalls);
  }

  public RunProgress afterTool(ToolStep step) {
    return new RunProgress(
        plus(messages, step.message()),
        steps,
        tokens + step.tokens(),
        cost.add(step.cost()),
        startedAt,
        waitedMillis,
        hasReadOutsideText || step.isOutsideText(),
        hasRepaired,
        sameCalls);
  }

  public RunProgress afterRepair(ContentRef message) {
    return new RunProgress(
        plus(messages, message),
        steps,
        tokens,
        cost,
        startedAt,
        waitedMillis,
        hasReadOutsideText,
        true,
        sameCalls);
  }

  /** The words of another agent are treated like any text from outside. */
  public RunProgress afterNews(ContentRef message) {
    return new RunProgress(
        plus(messages, message),
        steps,
        tokens,
        cost,
        startedAt,
        waitedMillis,
        true,
        hasRepaired,
        sameCalls);
  }

  public RunProgress afterWaiting(long millis) {
    return new RunProgress(
        messages,
        steps,
        tokens,
        cost,
        startedAt,
        waitedMillis + millis,
        hasReadOutsideText,
        hasRepaired,
        sameCalls);
  }

  public RunProgress countCall(String fingerprint) {
    Map<String, Integer> counts = new HashMap<>(sameCalls);
    counts.merge(fingerprint, 1, Integer::sum);
    return new RunProgress(
        messages,
        steps,
        tokens,
        cost,
        startedAt,
        waitedMillis,
        hasReadOutsideText,
        hasRepaired,
        counts);
  }

  /** An answer that builds on outside text says so, because a later run may read it. */
  public @Nullable ContentRef mark(@Nullable ContentRef answer) {
    return answer != null && hasReadOutsideText ? answer.asOutsideText() : answer;
  }

  private static List<ContentRef> plus(List<ContentRef> messages, ContentRef message) {
    List<ContentRef> all = new ArrayList<>(messages);
    all.add(message);
    return all;
  }
}
