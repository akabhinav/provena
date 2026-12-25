package com.provena.studio.pipeline.model;

import com.provena.contract.evaluation.EvaluationReport.CaseResult;
import com.provena.contract.evaluation.TestCase;
import com.provena.studio.release.model.AgentVersion;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** How the test of a version is going, in a form that a script can read. */
public record TestStatus(
    int version,
    AgentVersion.Status status,
    @Nullable Double score,
    List<String> problems,
    List<TestedCase> cases) {

  /** One case. It has no runs until it was tested. */
  public record TestedCase(
      String name, boolean isCritical, int runs, int passed, List<String> problems) {}

  public static TestStatus of(AgentVersion version) {
    Map<UUID, CaseResult> results =
        version.report() == null
            ? Map.of()
            : version.report().results().stream()
                .collect(Collectors.toMap(CaseResult::caseId, result -> result));
    return new TestStatus(
        version.bundle().version(),
        version.status(),
        version.score(),
        version.problems(),
        version.cases().stream().map(one -> tested(one, results.get(one.caseId()))).toList());
  }

  private static TestedCase tested(TestCase testCase, @Nullable CaseResult result) {
    return result == null
        ? new TestedCase(testCase.name(), testCase.isCritical(), 0, 0, List.of())
        : new TestedCase(
            testCase.name(),
            testCase.isCritical(),
            result.runs(),
            result.passed(),
            result.problems());
  }
}
