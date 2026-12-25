package com.provena.studio.pipeline.service;

import com.provena.platform.error.NotAllowedException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.studio.pipeline.model.KeyParts;
import com.provena.studio.pipeline.model.PipelineKey;
import com.provena.studio.pipeline.model.StartTest;
import com.provena.studio.pipeline.model.TestStatus;
import com.provena.studio.pipeline.repository.PipelineKeyRepository;
import com.provena.studio.pipeline.rules.KeyRules;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.service.TestVersionService;
import java.security.MessageDigest;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Tests an agent for a build pipeline. A key can only test its own agent. It can never publish a
 * version, change the draft or read real runs.
 */
@Service
public class PipelineTestService {

  /** Each test costs calls of a model, so a broken pipeline must not start them without end. */
  private static final int MOST_AT_ONCE = 3;

  private static final int WAIT_SECONDS = 60;

  private final PipelineKeyRepository pipelineKeyRepository;
  private final TestVersionService testVersionService;
  private final TenantSession tenantSession;

  public PipelineTestService(
      PipelineKeyRepository pipelineKeyRepository,
      TestVersionService testVersionService,
      TenantSession tenantSession) {
    this.pipelineKeyRepository = pipelineKeyRepository;
    this.testVersionService = testVersionService;
    this.tenantSession = tenantSession;
  }

  public TestStatus start(@Nullable String header, StartTest request) {
    Access access = open(header);
    long running =
        testVersionService.list(access.caller(), access.agentId()).stream()
            .filter(version -> version.status() == AgentVersion.Status.TESTING)
            .count();
    if (running >= MOST_AT_ONCE) {
      throw new TryAgainLaterException("Other tests of this agent are still running", WAIT_SECONDS);
    }
    return TestStatus.of(
        testVersionService.createFrom(
            access.caller(), access.agentId(), request.spec(), request.note()));
  }

  public TestStatus read(@Nullable String header, int version) {
    Access access = open(header);
    return testVersionService.list(access.caller(), access.agentId()).stream()
        .filter(one -> one.bundle().version() == version)
        .findFirst()
        .map(TestStatus::of)
        .orElseThrow(() -> new NotFoundException("The version"));
  }

  /** All refusals sound the same, so nobody learns which part of a key was right. */
  private Access open(@Nullable String header) {
    KeyParts parts = KeyRules.read(header).orElseThrow(PipelineTestService::refusal);
    UUID tenantId = parts.tenantId();
    PipelineKey key =
        tenantSession
            .inTransaction(tenantId, () -> pipelineKeyRepository.find(tenantId, parts.keyId()))
            .filter(found -> MessageDigest.isEqual(found.secretHash(), parts.hash()))
            .orElseThrow(PipelineTestService::refusal);
    tenantSession.inTransaction(
        tenantId, () -> pipelineKeyRepository.markUsed(tenantId, key.keyId()));
    Caller caller =
        new Caller(
            tenantId, "pipeline:" + key.keyId(), "Pipeline " + key.name(), Set.of(Roles.BUILDER));
    return new Access(caller, key.agentId());
  }

  private static NotAllowedException refusal() {
    return new NotAllowedException("This key does not work. Make a new one in the studio");
  }

  /** Who the pipeline is, and the only agent that it may test. */
  private record Access(Caller caller, UUID agentId) {}
}
