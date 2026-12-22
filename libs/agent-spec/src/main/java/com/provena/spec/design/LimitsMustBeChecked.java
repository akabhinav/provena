package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.RecordCheck;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolGrant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** A tool that acts alone must compare its values with a trusted record. */
final class LimitsMustBeChecked implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.tools().size(); index++) {
      ToolGrant grant = spec.tools().get(index);
      if (grant.actsAloneUpTo() != null && grant.verify().isEmpty()) {
        problems.add(
            DesignProblem.withoutFix(
                "unchecked-amount",
                grant.name()
                    + " acts alone, but its values are never compared with a trusted record.",
                "/tools/" + index + "/verify"));
      }
      problems.addAll(unknownRecords(grant, index, facts));
    }
    return problems;
  }

  private List<DesignProblem> unknownRecords(ToolGrant grant, int index, DesignFacts facts) {
    return grant.verify().stream()
        .map(RecordCheck::recordTool)
        .filter(tool -> isNotReadable(facts.tools().get(tool)))
        .map(tool ->
            DesignProblem.withoutFix(
                "record-not-readable",
                grant.name() + " is checked against " + tool + ", which is not a read tool.",
                "/tools/" + index + "/verify"))
        .toList();
  }

  private boolean isNotReadable(@Nullable ToolDescription tool) {
    return tool == null || tool.isWrite();
  }
}
