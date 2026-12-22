package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.SpecChange;
import java.util.List;
import java.util.stream.IntStream;

/** Every knowledge source in the spec must exist. */
final class KnowledgeMustExist implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return IntStream.range(0, spec.knowledge().size())
        .filter(index -> !facts.knowledgeSources().contains(spec.knowledge().get(index)))
        .mapToObj(index -> problem(spec.knowledge().get(index), index))
        .toList();
  }

  private DesignProblem problem(String source, int index) {
    String path = "/knowledge/" + index;
    return new DesignProblem(
        "knowledge-missing",
        "The knowledge source " + source + " does not exist or is not loaded yet.",
        path,
        List.of(new SpecChange(SpecChange.Kind.REMOVE, path, null)));
  }
}
