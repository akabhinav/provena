package com.provena.runtime.run.service;

import com.provena.contract.run.RunRecord;
import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.rules.ToolRoutes;
import com.provena.spec.SpecJson;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

/** Reads what really happened in a run, so that the studio can make a test case from it. */
@Service
public class RunRecordService {

  private static final Pattern FRAME =
      Pattern.compile("(?s)^<outside_text>\\n(.*)\\n</outside_text>$");

  private static final Set<StepSummary.StepKind> TOOL_STEPS =
      Set.of(StepSummary.StepKind.TOOL, StepSummary.StepKind.SEARCH);

  private final ReadRunsService readRunsService;
  private final RunContentService contentService;

  public RunRecordService(ReadRunsService readRunsService, RunContentService contentService) {
    this.readRunsService = readRunsService;
    this.contentService = contentService;
  }

  public RunRecord read(Caller caller, UUID runId) {
    RunRow run = readRunsService.requireVisible(caller, runId);
    UUID tenantId = caller.tenantId();
    Map<String, Object> answers = new LinkedHashMap<>();
    for (StepRow step : readRunsService.rowsOf(tenantId, runId)) {
      boolean hasAnswer =
          TOOL_STEPS.contains(step.kind())
              && "finished".equals(step.status())
              && step.output() != null;
      if (hasAnswer) {
        boolean isSearch = step.kind() == StepSummary.StepKind.SEARCH;
        answers.put(isSearch ? ToolRoutes.SEARCH : step.title(), answerOf(tenantId, step.output()));
      }
    }
    return new RunRecord(
        run.agentId(),
        run.version(),
        contentService.load(tenantId, run.input()),
        answers,
        run.answer() == null ? null : contentService.load(tenantId, run.answer()));
  }

  private Object answerOf(UUID tenantId, ContentRef ref) {
    String text = contentService.loadMessages(tenantId, List.of(ref)).getFirst().text();
    Matcher frame = FRAME.matcher(text);
    String content = frame.matches() ? frame.group(1) : text;
    try {
      return SpecJson.MAPPER.readValue(content, Object.class);
    } catch (JacksonException plainText) {
      return Map.of("text", content);
    }
  }
}
