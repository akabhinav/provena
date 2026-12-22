package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.SpecChange;
import java.util.List;
import java.util.stream.IntStream;

/** Every tool in the spec must be connected. */
final class ToolsMustExist implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return IntStream.range(0, spec.tools().size())
        .filter(index -> !facts.tools().containsKey(spec.tools().get(index).name()))
        .mapToObj(index -> problem(spec.tools().get(index).name(), index))
        .toList();
  }

  private DesignProblem problem(String tool, int index) {
    String path = "/tools/" + index;
    return new DesignProblem(
        "tool-not-connected",
        "The tool " + tool + " is not connected. Connect its app, or remove it.",
        path,
        List.of(new SpecChange(SpecChange.Kind.REMOVE, path, null)));
  }
}
