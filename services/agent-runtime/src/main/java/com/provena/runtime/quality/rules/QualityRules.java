package com.provena.runtime.quality.rules;

import com.provena.contract.evaluation.MetricScore;
import com.provena.contract.knowledge.ScoreAnswer.Points;
import com.provena.contract.knowledge.ScoreQuestion.Asked;
import com.provena.spec.Metric;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Turns the points of the judge into scores, and says which ones are too low. */
public final class QualityRules {

  private static final double MOST_POINTS = 10;
  private static final int PERCENT = 100;

  private QualityRules() {}

  /** A metric that nobody has explained cannot be measured. The design check names it. */
  public static List<Asked> questionsFor(List<Metric> metrics) {
    return metrics.stream()
        .filter(metric -> metric.question() != null)
        .map(metric -> new Asked(metric.name(), Objects.requireNonNull(metric.question())))
        .toList();
  }

  /** A metric that does not fit the run gets no score, instead of a full or an empty one. */
  public static List<MetricScore> scoresFrom(List<Metric> metrics, List<Points> given) {
    List<MetricScore> scores = new ArrayList<>();
    for (Metric metric : metrics) {
      given.stream()
          .filter(points -> points.name().equals(metric.name()) && points.points() != null)
          .findFirst()
          .ifPresent(points ->
              scores.add(
                  new MetricScore(
                      metric.name(),
                      Math.clamp(points.points(), 0, MOST_POINTS) / MOST_POINTS,
                      metric.minScore(),
                      points.reason())));
    }
    return scores;
  }

  public static List<String> problemsIn(List<MetricScore> scores) {
    return scores.stream()
        .filter(score -> !score.reachesGoal())
        .map(score ->
            "%s got %d of 100, but needs %d. %s"
                .formatted(
                    nameOf(score.metric()),
                    pointsOf(score.score()),
                    pointsOf(Objects.requireNonNull(score.minScore())),
                    score.reason()))
        .toList();
  }

  /** One score for each metric over all runs of a case. The worst run gives the reason. */
  public static List<MetricScore> average(List<List<MetricScore>> runs) {
    Map<String, List<MetricScore>> byMetric = new LinkedHashMap<>();
    runs.stream()
        .flatMap(List::stream)
        .forEach(score ->
            byMetric.computeIfAbsent(score.metric(), name -> new ArrayList<>()).add(score));
    return byMetric.values().stream().map(QualityRules::averageOf).toList();
  }

  private static MetricScore averageOf(List<MetricScore> scores) {
    double mean = scores.stream().mapToDouble(MetricScore::score).average().orElse(0);
    Optional<MetricScore> worst =
        scores.stream().min(Comparator.comparingDouble(MetricScore::score));
    MetricScore example = worst.orElseThrow();
    return new MetricScore(example.metric(), mean, example.minScore(), example.reason());
  }

  /** From 0 to 100, as people see it. */
  public static long pointsOf(double score) {
    return Math.round(score * PERCENT);
  }

  public static String nameOf(String metric) {
    String words = metric.replace('_', ' ');
    return "\"" + Character.toUpperCase(words.charAt(0)) + words.substring(1) + "\"";
  }
}
