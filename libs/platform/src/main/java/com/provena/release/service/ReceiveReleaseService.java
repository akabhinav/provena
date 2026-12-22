package com.provena.release.service;

import com.provena.platform.error.NotAllowedException;
import com.provena.platform.signing.SignatureCheck;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.release.model.ReleaseMessage;
import com.provena.release.model.ReleasedAgent;
import com.provena.release.repository.ReleaseRepository;
import com.provena.spec.AgentBundle;
import com.provena.spec.SpecJson;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Accepts a release from the studio after checking its signature. */
@Service
public class ReceiveReleaseService {

  private final TenantSession tenantSession;
  private final SignatureCheck signatureCheck;
  private final ReleaseRepository releaseRepository;
  private final ApplicationEventPublisher events;

  public ReceiveReleaseService(
      TenantSession tenantSession,
      SignatureCheck signatureCheck,
      ReleaseRepository releaseRepository,
      ApplicationEventPublisher events) {
    this.tenantSession = tenantSession;
    this.signatureCheck = signatureCheck;
    this.releaseRepository = releaseRepository;
    this.events = events;
  }

  @Transactional
  public void receive(UUID tenantId, ReleaseMessage message) {
    signatureCheck.requireValid(purposeFor(tenantId, message.purpose()), message.bundle());
    AgentBundle bundle = SpecJson.read(message.bundle().text(), AgentBundle.class);
    tenantSession.open(tenantId);
    releaseRepository.save(tenantId, bundle, ReleaseMessage.LIVE.equals(message.purpose()));
    if (message.deployment() != null) {
      deploy(tenantId, message.deployment());
      events.publishEvent(new AgentDeployed(tenantId, bundle, message.deployment()));
    }
  }

  /** The tenant is signed too, so one company's release cannot be replayed into another. */
  public static String purposeFor(UUID tenantId, String purpose) {
    return purpose + ":" + tenantId;
  }

  private void deploy(UUID tenantId, Deployment deployment) {
    boolean mayGoLive =
        releaseRepository
            .find(tenantId, deployment.agentId(), deployment.liveVersion())
            .map(ReleasedAgent::isApprovedForLive)
            .orElse(false);
    if (!mayGoLive) {
      throw new NotAllowedException("This version has not passed its release gate");
    }
    releaseRepository.saveDeployment(tenantId, deployment);
  }
}
