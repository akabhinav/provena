package com.provena.studio.release.service;

import com.provena.platform.security.Caller;
import com.provena.spec.SpecSchema;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.agent.service.CheckDesignService;
import com.provena.studio.release.client.RunSideClient;
import com.provena.studio.release.model.AutonomyOffer;
import com.provena.studio.release.rules.AutonomyRules;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Looks at how people decided, and offers more freedom where the agent has earned it. */
@Service
public class AutonomyService {

  private final BuildAgentService buildAgentService;
  private final RunSideClient runSideClient;

  public AutonomyService(BuildAgentService buildAgentService, RunSideClient runSideClient) {
    this.buildAgentService = buildAgentService;
    this.runSideClient = runSideClient;
  }

  public List<AutonomyOffer> offers(Caller caller, UUID agentId) {
    JsonNode draft = buildAgentService.require(caller.tenantId(), agentId).draft();
    if (!SpecSchema.problemsIn(draft).isEmpty()) {
      return List.of();
    }
    return AutonomyRules.offers(
        CheckDesignService.read(draft), runSideClient.countSuggestions(caller, agentId));
  }
}
