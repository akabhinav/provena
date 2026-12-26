package com.provena.studio.agent.controller;

import com.provena.platform.security.Caller;
import com.provena.spec.design.DesignProblem;
import com.provena.studio.agent.model.AgentPlan;
import com.provena.studio.agent.model.AgentSummary;
import com.provena.studio.agent.model.AgentView;
import com.provena.studio.agent.model.AskCopilot;
import com.provena.studio.agent.model.AskPlan;
import com.provena.studio.agent.model.CopilotAnswer;
import com.provena.studio.agent.model.NewAgent;
import com.provena.studio.agent.model.PlannedAgent;
import com.provena.studio.agent.model.SaveDraft;
import com.provena.studio.agent.model.Template;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.agent.service.CheckDesignService;
import com.provena.studio.agent.service.CopilotService;
import com.provena.studio.agent.service.PlanAgentService;
import com.provena.studio.agent.service.TemplateService;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Lets builders create agents and change their drafts. */
@RestController
@RequestMapping("/v1")
public class AgentController {

  private final BuildAgentService buildAgentService;
  private final CheckDesignService checkDesignService;
  private final CopilotService copilotService;
  private final PlanAgentService planAgentService;
  private final TemplateService templateService;

  public AgentController(
      BuildAgentService buildAgentService,
      CheckDesignService checkDesignService,
      CopilotService copilotService,
      PlanAgentService planAgentService,
      TemplateService templateService) {
    this.buildAgentService = buildAgentService;
    this.checkDesignService = checkDesignService;
    this.copilotService = copilotService;
    this.planAgentService = planAgentService;
    this.templateService = templateService;
  }

  @GetMapping("/templates")
  public Collection<Template> templates() {
    return templateService.list();
  }

  @GetMapping("/agents")
  public List<AgentSummary> list(Caller caller) {
    return buildAgentService.list(caller);
  }

  @PostMapping("/agents")
  @ResponseStatus(HttpStatus.CREATED)
  public AgentView create(Caller caller, @Valid @RequestBody NewAgent request) {
    return buildAgentService.create(caller, request);
  }

  /** Plans an agent from a wish. Nothing is saved. */
  @PostMapping("/agent-plans")
  public AgentPlan plan(Caller caller, @Valid @RequestBody AskPlan wish) {
    return planAgentService.plan(caller, wish);
  }

  @PostMapping("/agents/planned")
  @ResponseStatus(HttpStatus.CREATED)
  public AgentView createPlanned(Caller caller, @Valid @RequestBody PlannedAgent planned) {
    return planAgentService.create(caller, planned);
  }

  @GetMapping("/agents/{agentId}")
  public AgentView read(Caller caller, @PathVariable UUID agentId) {
    return buildAgentService.read(caller, agentId);
  }

  @PutMapping("/agents/{agentId}/draft")
  public AgentView save(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody SaveDraft request) {
    return buildAgentService.save(caller, agentId, request);
  }

  /** Checks a spec that is still only on the person's screen. */
  @PostMapping("/design-check")
  public List<DesignProblem> check(Caller caller, @RequestBody JsonNode spec) {
    return checkDesignService.check(caller, spec);
  }

  @PostMapping("/copilot")
  public CopilotAnswer ask(Caller caller, @Valid @RequestBody AskCopilot question) {
    return copilotService.ask(caller, question);
  }
}
