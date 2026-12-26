package com.provena.runtime.run.service;

import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.AppQuestion;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.spec.ToolDescription;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Lets a model play the apps while a person tries a draft. No real app is asked. */
@Service
public class PlayAppService {

  private final FindAgentService findAgentService;
  private final RunRecordService runRecordService;
  private final KnowledgeClient knowledgeClient;

  public PlayAppService(
      FindAgentService findAgentService,
      RunRecordService runRecordService,
      KnowledgeClient knowledgeClient) {
    this.findAgentService = findAgentService;
    this.runRecordService = runRecordService;
    this.knowledgeClient = knowledgeClient;
  }

  /** The played answer under the name of its tool, as in a prepared test case. */
  Map<String, Object> answer(ToolAsk ask) {
    RunPlan plan = ask.plan();
    String does =
        findAgentService.bundleOf(plan).tools().stream()
            .filter(tool -> tool.name().equals(ask.tool()))
            .map(ToolDescription::description)
            .findFirst()
            .orElse("");
    Map<String, Object> earlier = runRecordService.read(plan.caller(), plan.runId()).toolAnswers();
    AppQuestion question = new AppQuestion(ask.tool(), does, ask.arguments(), earlier);
    return Map.of(ask.tool(), knowledgeClient.playApp(plan.caller(), question).answer());
  }
}
