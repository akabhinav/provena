package com.provena.studio.release.service;

import com.provena.platform.security.Caller;
import com.provena.platform.signing.SignedText;
import com.provena.platform.signing.TextSigner;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.release.model.ReleaseMessage;
import com.provena.release.service.ReceiveReleaseService;
import com.provena.spec.SpecJson;
import com.provena.studio.release.client.RunSideClient;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.model.ReleaseTask;
import com.provena.studio.release.repository.LiveAgentRepository;
import com.provena.studio.release.repository.ReleaseOutboxRepository;
import com.provena.studio.release.repository.VersionRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Tells the run side what is live. It keeps trying until both services have heard it. */
@Service
public class SendReleasesService {

  private static final Logger log = LoggerFactory.getLogger(SendReleasesService.class);

  private final ReleaseOutboxRepository releaseOutboxRepository;
  private final VersionRepository versionRepository;
  private final LiveAgentRepository liveAgentRepository;
  private final TenantSession tenantSession;
  private final RunSideClient runSideClient;
  private final TextSigner textSigner;

  public SendReleasesService(
      ReleaseOutboxRepository releaseOutboxRepository,
      VersionRepository versionRepository,
      LiveAgentRepository liveAgentRepository,
      TenantSession tenantSession,
      RunSideClient runSideClient,
      TextSigner textSigner) {
    this.releaseOutboxRepository = releaseOutboxRepository;
    this.versionRepository = versionRepository;
    this.liveAgentRepository = liveAgentRepository;
    this.tenantSession = tenantSession;
    this.runSideClient = runSideClient;
    this.textSigner = textSigner;
  }

  @Scheduled(fixedDelay = 500)
  public void sendAll() {
    for (ReleaseTask task : releaseOutboxRepository.findNext(100)) {
      try {
        send(task);
        releaseOutboxRepository.remove(task);
      } catch (RuntimeException failure) {
        log.warn("The release of agent {} could not be sent yet", task.agentId(), failure);
      }
    }
  }

  private void send(ReleaseTask task) {
    UUID tenantId = task.tenantId();
    ReleaseMessage message =
        tenantSession.inTransaction(
            tenantId,
            () -> {
              Deployment live = liveAgentRepository.find(tenantId, task.agentId()).orElseThrow();
              AgentVersion version =
                  versionRepository
                      .find(tenantId, task.agentId(), live.liveVersion())
                      .orElseThrow();
              return sign(tenantId, version, live);
            });
    runSideClient.send(Caller.service(tenantId, "studio-api"), task.target(), message);
  }

  private ReleaseMessage sign(UUID tenantId, AgentVersion version, Deployment live) {
    String purpose = ReceiveReleaseService.purposeFor(tenantId, ReleaseMessage.LIVE);
    SignedText signed = textSigner.sign(purpose, SpecJson.write(version.bundle()));
    return new ReleaseMessage(signed, ReleaseMessage.LIVE, live);
  }
}
