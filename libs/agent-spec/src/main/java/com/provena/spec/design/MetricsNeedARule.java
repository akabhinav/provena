package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.Metric;
import java.util.List;
import java.util.stream.IntStream;

/** The judge must know what a metric of the company means. */
final class MetricsNeedARule implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    List<Metric> metrics = spec.release().measured();
    return IntStream.range(0, metrics.size())
        .filter(index -> metrics.get(index).question() == null)
        .mapToObj(index ->
            new DesignProblem(
                "metric-without-rule",
                "Say what \"" + metrics.get(index).name() + "\" measures.",
                "/release/metrics/" + index,
                List.of()))
        .toList();
  }
}
