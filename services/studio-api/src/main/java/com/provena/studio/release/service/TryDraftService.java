package com.provena.studio.release.service;

import com.provena.contract.run.StartedTry;
import com.provena.contract.run.TryRequest;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.spec.AgentBundle;
import com.provena.studio.agent.model.Agent;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.release.client.RunSideClient;
import com.provena.studio.release.model.TryDraft;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets a builder talk with a draft before it is tested or published. */
@Service
public class TryDraftService {

  private final BuildAgentService buildAgentService;
  private final FreezeDraftService freezeDraftService;
  private final SendTestReleaseService sendTestReleaseService;
  private final RunSideClient runSideClient;

  public TryDraftService(
      BuildAgentService buildAgentService,
      FreezeDraftService freezeDraftService,
      SendTestReleaseService sendTestReleaseService,
      RunSideClient runSideClient) {
    this.buildAgentService = buildAgentService;
    this.freezeDraftService = freezeDraftService;
    this.sendTestReleaseService = sendTestReleaseService;
    this.runSideClient = runSideClient;
  }

  /**
   * The number of a draft is its revision below zero, so it can never be mixed up with a version.
   */
  public StartedTry start(Caller caller, UUID agentId, TryDraft request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    Agent agent = buildAgentService.require(caller.tenantId(), agentId);
    AgentBundle bundle =
        freezeDraftService.freeze(caller, agentId, -agent.revision(), agent.draft());
    sendTestReleaseService.send(caller.tenantId(), bundle);
    return runSideClient.startTry(
        caller,
        new TryRequest(agentId, bundle.version(), request.input(), request.conversationId()));
  }
}
