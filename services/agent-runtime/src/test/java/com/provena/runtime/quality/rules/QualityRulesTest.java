package com.provena.runtime.quality.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.evaluation.MetricScore;
import com.provena.contract.knowledge.ScoreAnswer.Points;
import com.provena.spec.Metric;
import com.provena.spec.StandardMetric;
import java.util.List;
import org.junit.jupiter.api.Test;

class QualityRulesTest {

  private static final Metric STRICT = new Metric("task_done", null, 0.7);
  private static final Metric WATCHED = new Metric("no_waste", null, null);

  @Test
  void onlyAMetricWithAGoalCanFailARun() {
    List<MetricScore> scores =
        QualityRules.scoresFrom(
            List.of(STRICT, WATCHED),
            List.of(
                new Points("task_done", 6, "One item is missing"),
                new Points("no_waste", 1, "Slow")));

    assertThat(QualityRules.problemsIn(scores))
        .containsExactly("\"Task done\" got 60 of 100, but needs 70. One item is missing");
  }

  @Test
  void exactlyTheGoalIsEnough() {
    List<MetricScore> scores =
        QualityRules.scoresFrom(List.of(STRICT), List.of(new Points("task_done", 7, "Fine")));

    assertThat(QualityRules.problemsIn(scores)).isEmpty();
  }

  @Test
  void aMetricThatDoesNotFitHasNoScore() {
    assertThat(
            QualityRules.scoresFrom(List.of(STRICT), List.of(new Points("task_done", null, "-"))))
        .isEmpty();
  }

  @Test
  void theWorstRunExplainsTheAverage() {
    List<MetricScore> average =
        QualityRules.average(
            List.of(
                List.of(new MetricScore("task_done", 1, 0.7, "Good")),
                List.of(new MetricScore("task_done", 0.5, 0.7, "Forgot the date"))));

    assertThat(average).containsExactly(new MetricScore("task_done", 0.75, 0.7, "Forgot the date"));
  }

  @Test
  void everyStandardMetricHasAQuestionAndAnOwnOneNeedsARule() {
    assertThat(QualityRules.questionsFor(StandardMetric.usual())).hasSize(4);
    assertThat(QualityRules.questionsFor(List.of(new Metric("our tone", null, null)))).isEmpty();
  }
}
