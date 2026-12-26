package com.provena.runtime.run.service;

import com.provena.contract.run.StartedTry;
import com.provena.contract.run.TryRequest;
import com.provena.platform.security.Caller;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.rules.InputRules;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Runs a draft for the person who builds it. It is a test, so it touches no business app. */
@Service
public class TryDraftService {

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final StartRunService startRunService;

  public TryDraftService(
      FindAgentService findAgentService,
      RunContentService contentService,
      StartRunService startRunService) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.startRunService = startRunService;
  }

  public StartedTry start(Caller caller, TryRequest request) {
    UUID tenantId = caller.tenantId();
    AgentSpec spec = findAgentService.bundle(tenantId, request.agentId(), request.version()).spec();
    UUID runId = UUID.randomUUID();
    String text = InputRules.clean(spec, request.input());
    RunPlan plan =
        new RunPlan(
            caller,
            runId,
            request.agentId(),
            request.version(),
            RunMode.TEST,
            true,
            contentService.saveInput(tenantId, runId, text, false),
            RunBudget.from(spec.limits()),
            request.conversationId(),
            null,
            null,
            null,
            null);
    RunRow run = RunRow.queued(plan, RunOrigin.DRAFT, spec.name(), StartRunService.titleOf(text));
    return new StartedTry(startRunService.save(tenantId, "draft:" + runId, run).runId());
  }
}
