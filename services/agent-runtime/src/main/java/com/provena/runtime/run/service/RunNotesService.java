package com.provena.runtime.run.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/** Saves the small texts that the system itself adds to a conversation. */
@Service
public class RunNotesService {

  private static final DateTimeFormatter TIME =
      DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(ZoneOffset.UTC);

  private final RunContentService contentService;
  private final RecordStepService recordStepService;

  public RunNotesService(RunContentService contentService, RecordStepService recordStepService) {
    this.contentService = contentService;
    this.recordStepService = recordStepService;
  }

  public ContentRef saveInstruction(RunPlan plan, String stepKey, String text) {
    return contentService.saveMessage(
        plan, stepKey, new ChatMessage(ChatMessage.Role.USER, text, List.of(), null));
  }

  public ContentRef saveAnswer(RunPlan plan, String text) {
    return contentService.saveText(plan, "answer", text);
  }

  public void saveWait(RunPlan plan, String stepKey, long untilMillis) {
    String title = "Waits until " + TIME.format(Instant.ofEpochMilli(untilMillis)) + " UTC";
    recordStepService.record(
        plan.tenantId(),
        new StepRow(
            plan.runId(),
            stepKey,
            StepSummary.StepKind.WAIT,
            title,
            "finished",
            null,
            null,
            0,
            BigDecimal.ZERO,
            0));
  }

  public ToolStep saveRefusal(ToolAsk ask, String reason) {
    String name = RunContentService.nameOf(ask.callId());
    ContentRef message = contentService.saveToolMessage(ask, reason, false);
    recordStepService.record(
        ask.plan().tenantId(),
        new StepRow(
            ask.plan().runId(),
            name,
            StepSummary.StepKind.PERSON,
            ask.tool(),
            "not done",
            contentService.saveText(ask.plan(), name + "-input", SpecJson.write(ask.arguments())),
            message,
            0,
            BigDecimal.ZERO,
            0));
    return new ToolStep(ToolOutcome.Status.REFUSED, message, null, reason, false, null, 0, null);
  }
}
