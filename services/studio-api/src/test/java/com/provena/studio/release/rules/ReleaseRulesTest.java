package com.provena.studio.release.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationReport.CaseResult;
import com.provena.contract.evaluation.TestCase;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.Limits;
import com.provena.spec.ModelChoice;
import com.provena.spec.ModelTier;
import com.provena.spec.Money;
import com.provena.studio.release.rules.ReleaseRules.Verdict;
import com.provena.studio.testing.rules.SecurityCases;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReleaseRulesTest {

  private static final AgentSpec SPEC =
      new AgentSpec(
          "checker",
          "Checker",
          AgentType.TASK,
          "Checks",
          new ModelChoice(ModelTier.FAST, null),
          null,
          null,
          null,
          new Limits(5, 5, 5000, new Money(BigDecimal.TEN, "INR")),
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null);

  @Test
  void aVersionThatPassesEverythingMayBePublished() {
    assertThat(decide(testCase(false), 5).isPassed()).isTrue();
  }

  @Test
  void oneFailureOfACriticalCaseIsEnoughToStop() {
    TestCase normal = testCase(false);
    TestCase critical = testCase(true);
    EvaluationReport report = report(List.of(result(normal, 95, 95), result(critical, 5, 4)));

    Verdict verdict = ReleaseRules.decide(SPEC, List.of(normal, critical), report);

    assertThat(verdict.score()).isGreaterThan(0.98);
    assertThat(verdict.problems())
        .singleElement()
        .asString()
        .contains("critical")
        .contains("1 of 5");
  }

  @Test
  void aLowScoreStopsTheRelease() {
    assertThat(decide(testCase(false), 4).problems())
        .singleElement()
        .asString()
        .contains("80%")
        .contains("90%");
  }

  @Test
  void aCaseWithoutAResultStopsTheRelease() {
    Verdict verdict = ReleaseRules.decide(SPEC, List.of(testCase(false)), report(List.of()));
    assertThat(verdict.problems()).anyMatch(problem -> problem.contains("was not tested"));
  }

  @Test
  void theBuiltInCasesAloneAreNotEnough() {
    AgentBundle bundle = new AgentBundle(UUID.randomUUID(), 1, SPEC, List.of());
    List<TestCase> cases = SecurityCases.forAgent(bundle);
    List<CaseResult> results = cases.stream().map(test -> result(test, 5, 5)).toList();
    assertThat(ReleaseRules.decide(SPEC, cases, report(results)).problems())
        .containsExactly("It has no confirmed test case of its own");
  }

  private static Verdict decide(TestCase testCase, int passed) {
    return ReleaseRules.decide(
        SPEC, List.of(testCase), report(List.of(result(testCase, 5, passed))));
  }

  private static TestCase testCase(boolean isCritical) {
    return new TestCase(UUID.randomUUID(), "A case", "in", null, false, null, isCritical);
  }

  private static CaseResult result(TestCase testCase, int runs, int passed) {
    return new CaseResult(testCase.caseId(), runs, passed, null, BigDecimal.ZERO, null, null);
  }

  private static EvaluationReport report(List<CaseResult> results) {
    return new EvaluationReport(UUID.randomUUID(), true, results);
  }
}
