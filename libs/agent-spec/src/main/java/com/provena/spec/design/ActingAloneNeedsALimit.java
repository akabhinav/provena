package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.Autonomy;
import com.provena.spec.SpecChange;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import java.util.List;
import java.util.stream.IntStream;

/** A tool that moves money may act alone only inside a limit. */
final class ActingAloneNeedsALimit implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return IntStream.range(0, spec.tools().size())
        .filter(index -> isUnlimited(spec.tools().get(index), facts))
        .mapToObj(index -> problem(spec.tools().get(index).name(), index))
        .toList();
  }

  private boolean isUnlimited(ToolGrant grant, DesignFacts facts) {
    ToolDescription tool = facts.tools().get(grant.name());
    boolean movesMoney = tool != null && tool.risk() == ToolRisk.MONEY;
    return movesMoney && grant.autonomy() == Autonomy.ACT && grant.actsAloneUpTo() == null;
  }

  private DesignProblem problem(String tool, int index) {
    String path = "/tools/" + index;
    return new DesignProblem(
        "unlimited-spending",
        tool + " moves money by itself with no limit. Set a limit, or ask a person first.",
        path,
        List.of(new SpecChange(SpecChange.Kind.SET, path + "/autonomy", "ask_first")));
  }
}
