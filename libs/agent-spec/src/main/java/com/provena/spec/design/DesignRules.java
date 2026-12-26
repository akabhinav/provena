package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import java.util.List;

/** Runs every design rule. Plain code decides, never a model. */
public final class DesignRules {

  private static final List<DesignRule> ALL =
      List.of(
          new ToolsMustExist(),
          new WritesNeedAnApprover(),
          new BuildersMustNotApproveMoney(),
          new ActingAloneNeedsALimit(),
          new LimitsMustBeChecked(),
          new KnowledgeMustExist(),
          new TeamsMustNotCircle(),
          new TeamToolsMustFit(),
          new TalkPartnersMustExist(),
          new StepsMustConnect(),
          new StepsMustBeComplete(),
          new ValuesMustComeFromBefore(),
          new TypeMustHaveItsParts(),
          new AnswersMustCite(),
          new MetricsNeedARule(),
          new SkillsMustBeOfUse());

  private DesignRules() {}

  public static List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return ALL.stream().flatMap(rule -> rule.check(spec, facts).stream()).toList();
  }
}
