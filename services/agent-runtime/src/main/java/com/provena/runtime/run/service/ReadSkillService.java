package com.provena.runtime.run.service;

import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.spec.Skill;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Gives an agent the text of a skill. It comes from the signed version, so it can be trusted. */
@Service
public class ReadSkillService {

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final RunNotesService runNotesService;

  public ReadSkillService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      RunNotesService runNotesService) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.runNotesService = runNotesService;
  }

  public ToolStep read(ToolAsk ask) {
    String wanted = String.valueOf(ask.arguments().get("name"));
    Optional<Skill> skill = findAgentService.bundleOf(ask.plan()).spec().skill(wanted);
    if (skill.isEmpty()) {
      return runNotesService.saveRefusal(ask, "You have no skill with this name");
    }
    ContentRef message = contentService.saveToolMessage(ask, skill.get().text(), false);
    record(ask, message);
    return new ToolStep(
        ToolOutcome.Status.FINISHED,
        message,
        Map.of("skill", skill.get().name()),
        null,
        false,
        null,
        0,
        null);
  }

  private void record(ToolAsk ask, ContentRef message) {
    RunPlan plan = ask.plan();
    String name = RunContentService.nameOf(ask.callId());
    ContentRef asked =
        contentService.saveText(plan, name + "-input", SpecJson.write(ask.arguments()));
    recordStepService.record(
        plan.tenantId(),
        new StepRow(
            plan.runId(),
            name,
            StepSummary.StepKind.SKILL,
            ask.tool(),
            "finished",
            asked,
            message,
            0,
            BigDecimal.ZERO,
            0));
  }
}
