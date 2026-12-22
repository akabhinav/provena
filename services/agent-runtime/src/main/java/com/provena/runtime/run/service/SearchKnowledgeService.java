package com.provena.runtime.run.service;

import com.provena.contract.knowledge.SearchAnswer;
import com.provena.contract.knowledge.SearchQuestion;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Searches the collections that this agent may use, with the rights of the person behind the run.
 */
@Service
public class SearchKnowledgeService {

  private static final int PASSAGES = 6;

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final KnowledgeClient knowledgeClient;

  public SearchKnowledgeService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      KnowledgeClient knowledgeClient) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.knowledgeClient = knowledgeClient;
  }

  public ToolStep search(ToolAsk ask) {
    Instant started = Instant.now();
    AgentSpec spec = findAgentService.bundleOf(ask.plan()).spec();
    String query = String.valueOf(ask.arguments().getOrDefault("query", ""));
    Object found = find(ask, spec, query);
    ContentRef message = contentService.saveToolMessage(ask, SpecJson.write(found), true);
    String name = RunContentService.nameOf(ask.callId());
    recordStepService.record(
        ask.plan().tenantId(),
        new StepRow(
            ask.plan().runId(),
            name,
            StepSummary.StepKind.SEARCH,
            query,
            "finished",
            contentService.saveText(ask.plan(), name + "-input", SpecJson.write(ask.arguments())),
            message,
            0,
            BigDecimal.ZERO,
            Duration.between(started, Instant.now()).toMillis()));
    boolean isWorkflow = spec.type() == AgentType.WORKFLOW;
    return new ToolStep(
        ToolOutcome.Status.FINISHED, message, isWorkflow ? found : null, null, true, null, 0, null);
  }

  /** A test case may bring its own passages. Then the test does not change with the documents. */
  private Object find(ToolAsk ask, AgentSpec spec, String query) {
    RunPlan.Rehearsal rehearsal = ask.plan().rehearsal();
    if (rehearsal != null) {
      String answers = contentService.load(ask.plan().tenantId(), rehearsal.toolAnswers());
      Object prepared = SpecJson.readValues(answers).get(ask.tool());
      if (prepared != null) {
        return prepared;
      }
    }
    SearchAnswer answer =
        knowledgeClient.search(
            ask.plan().caller(), new SearchQuestion(spec.knowledge(), query, PASSAGES));
    return answer.passages().isEmpty()
        ? Map.of("passages", List.of(), "note", "Nothing fits this question")
        : answer;
  }
}
