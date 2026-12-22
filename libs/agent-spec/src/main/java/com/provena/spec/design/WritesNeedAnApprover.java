package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.SpecChange;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolGrant;
import java.util.List;
import java.util.stream.IntStream;

/** A tool that changes something needs a named approver, because any write can end up asking. */
final class WritesNeedAnApprover implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return IntStream.range(0, spec.tools().size())
        .filter(index -> needsApprover(spec.tools().get(index), facts))
        .mapToObj(index -> problem(spec.tools().get(index).name(), index))
        .toList();
  }

  private boolean needsApprover(ToolGrant grant, DesignFacts facts) {
    ToolDescription tool = facts.tools().get(grant.name());
    return tool != null && tool.isWrite() && grant.approver() == null;
  }

  private DesignProblem problem(String tool, int index) {
    String path = "/tools/" + index + "/approver";
    return new DesignProblem(
        "missing-approver",
        tool + " changes data, but nobody is named to approve it.",
        path,
        List.of(new SpecChange(SpecChange.Kind.SET, path, "role:manager")));
  }
}
