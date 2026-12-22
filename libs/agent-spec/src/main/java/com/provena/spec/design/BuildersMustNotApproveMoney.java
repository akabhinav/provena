package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.SpecChange;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import java.util.List;
import java.util.stream.IntStream;

/** Whoever builds an agent must not also approve the money that it moves. */
final class BuildersMustNotApproveMoney implements DesignRule {

  private static final String BUILDER = "role:builder";

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return IntStream.range(0, spec.tools().size())
        .filter(index -> isOpenToBuilders(spec.tools().get(index), facts))
        .mapToObj(index -> problem(spec.tools().get(index).name(), index))
        .toList();
  }

  private boolean isOpenToBuilders(ToolGrant grant, DesignFacts facts) {
    ToolDescription tool = facts.tools().get(grant.name());
    return tool != null && tool.risk() == ToolRisk.MONEY && BUILDER.equals(grant.approver());
  }

  private DesignProblem problem(String tool, int index) {
    String path = "/tools/" + index + "/approver";
    return new DesignProblem(
        "builder-approves",
        tool + " moves money, so somebody other than a builder must approve it.",
        path,
        List.of(new SpecChange(SpecChange.Kind.SET, path, "role:manager")));
  }
}
