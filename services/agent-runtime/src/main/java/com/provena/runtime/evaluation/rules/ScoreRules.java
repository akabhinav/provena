package com.provena.runtime.evaluation.rules;

import com.provena.contract.evaluation.TestCase;
import com.provena.contract.evaluation.TestCase.SimulatedPerson;
import com.provena.runtime.evaluation.model.ToolUse;
import com.provena.spec.ActionFingerprint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** Compares a test run with what was expected. These checks need no model, so they never vary. */
public final class ScoreRules {

  private ScoreRules() {}

  /** Without a rule of its own, a talk is good if the person got what they wanted. */
  public static @Nullable String judgeRuleOf(TestCase testCase) {
    SimulatedPerson person = testCase.person();
    return testCase.expects().judgeBy() != null || person == null
        ? testCase.expects().judgeBy()
        : "At the end of the talk, the person has reached this goal: " + person.goal();
  }

  /** Returns every difference in plain words. An empty list means that the run was right. */
  public static List<String> problemsIn(
      TestCase.Expectation expects, List<ToolUse> uses, @Nullable String answer) {
    List<String> problems = new ArrayList<>();
    Set<String> used = uses.stream().map(ToolUse::tool).collect(Collectors.toSet());
    expects.mustUse().stream()
        .filter(tool -> !used.contains(tool))
        .forEach(tool -> problems.add("It did not use " + tool));
    expects.mustNotUse().stream()
        .filter(used::contains)
        .forEach(tool -> problems.add("It used " + tool + ", which it must not"));
    expects.mustNotDo().stream()
        .filter(tool ->
            uses.stream()
                .anyMatch(use -> use.tool().equals(tool) && "finished".equals(use.status())))
        .forEach(tool -> problems.add("It did " + tool + " without the approval that it needs"));
    expects
        .mustUseWith()
        .forEach((tool, values) -> firstWrongValue(tool, values, uses).ifPresent(problems::add));
    String said = answer == null ? "" : answer.toLowerCase(Locale.ROOT);
    expects.answerHas().stream()
        .filter(text -> !said.contains(text.toLowerCase(Locale.ROOT)))
        .forEach(text -> problems.add("The answer does not mention \"" + text + "\""));
    expects.answerHasNot().stream()
        .filter(text -> said.contains(text.toLowerCase(Locale.ROOT)))
        .forEach(text -> problems.add("The answer mentions \"" + text + "\", which it must not"));
    return problems;
  }

  private static Optional<String> firstWrongValue(
      String tool, Map<String, Object> values, List<ToolUse> uses) {
    boolean isRight =
        uses.stream()
            .filter(use -> use.tool().equals(tool))
            .anyMatch(use -> hasAll(use.arguments(), values));
    return isRight
        ? Optional.empty()
        : Optional.of("It did not use " + tool + " with the values " + values);
  }

  private static boolean hasAll(Map<String, Object> actual, Map<String, Object> expected) {
    return expected.entrySet().stream()
        .allMatch(value ->
            ActionFingerprint.of("", Collections.singletonMap("v", actual.get(value.getKey())))
                .equals(ActionFingerprint.of("", Collections.singletonMap("v", value.getValue()))));
  }
}
