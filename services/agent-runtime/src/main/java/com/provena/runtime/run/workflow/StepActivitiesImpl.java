package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.service.AskModelService;
import com.provena.runtime.run.service.CustomAgentService;
import com.provena.runtime.run.service.SearchKnowledgeService;
import com.provena.runtime.run.service.UseToolService;
import org.springframework.stereotype.Component;

/** Connects the steps of a run to the services that do the work. */
@Component
public class StepActivitiesImpl
    implements ModelActivities, ReadActivities, WriteActivities, SearchActivities {

  private final AskModelService askModelService;
  private final UseToolService useToolService;
  private final SearchKnowledgeService searchKnowledgeService;
  private final CustomAgentService customAgentService;

  public StepActivitiesImpl(
      AskModelService askModelService,
      UseToolService useToolService,
      SearchKnowledgeService searchKnowledgeService,
      CustomAgentService customAgentService) {
    this.askModelService = askModelService;
    this.useToolService = useToolService;
    this.searchKnowledgeService = searchKnowledgeService;
    this.customAgentService = customAgentService;
  }

  @Override
  public ModelStep askModel(ModelAsk ask) {
    return ActivityFailures.translate(() -> askModelService.ask(ask));
  }

  @Override
  public ToolStep readTool(ToolAsk ask) {
    return ActivityFailures.translate(() -> useToolService.use(ask));
  }

  @Override
  public ToolStep useTool(ToolAsk ask) {
    return ActivityFailures.translate(() -> useToolService.use(ask));
  }

  @Override
  public RunResult runCustomAgent(RunPlan plan) {
    return ActivityFailures.translate(() -> customAgentService.run(plan));
  }

  @Override
  public ToolStep searchKnowledge(ToolAsk ask) {
    return ActivityFailures.translate(() -> searchKnowledgeService.search(ask));
  }
}
