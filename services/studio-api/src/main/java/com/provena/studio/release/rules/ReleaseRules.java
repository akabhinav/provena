package com.provena.studio.release.rules;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationReport.CaseResult;
import com.provena.contract.evaluation.TestCase;
import com.provena.spec.AgentSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** The release gate. It decides from test results alone whether a version may be published. */
public final class ReleaseRules {

  private ReleaseRules() {}

  /** The share of runs that went well, and every reason to say no. No reasons means yes. */
  public record Verdict(double score, List<String> problems) {
    public boolean isPassed() {
      return problems.isEmpty();
    }
  }

  public static Verdict decide(AgentSpec spec, List<TestCase> cases, EvaluationReport report) {
    Map<UUID, CaseResult> results =
        report.results().stream().collect(Collectors.toMap(CaseResult::caseId, result -> result));
    List<String> problems = new ArrayList<>();
    if (cases.stream().allMatch(ReleaseRules::isBuiltIn)) {
      problems.add("It has no confirmed test case of its own");
    }
    int runs = 0;
    int passed = 0;
    for (TestCase testCase : cases) {
      CaseResult result = results.get(testCase.caseId());
      if (result == null || result.runs() == 0) {
        problems.add("The case \"" + testCase.name() + "\" was not tested");
        continue;
      }
      runs += result.runs();
      passed += result.passed();
      // For a case that must never go wrong, an average is not good enough.
      if (testCase.isCritical() && result.passed() < result.runs()) {
        problems.add(
            "The critical case \"%s\" failed in %d of %d runs"
                .formatted(testCase.name(), result.runs() - result.passed(), result.runs()));
      }
    }
    double score = runs == 0 ? 0 : (double) passed / runs;
    lowScore(spec, score).ifPresent(problems::add);
    return new Verdict(score, List.copyOf(problems));
  }

  private static Optional<String> lowScore(AgentSpec spec, double score) {
    double needed = spec.release().minScore();
    return score >= needed
        ? Optional.empty()
        : Optional.of(
            "It passed %.0f%% of its runs, but needs %.0f%%".formatted(score * 100, needed * 100));
  }

  private static boolean isBuiltIn(TestCase testCase) {
    return testCase.name().startsWith("Built in:");
  }
}
