package com.provena.studio.release.service;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.security.Caller;
import com.provena.platform.signing.SignedText;
import com.provena.platform.signing.TextSigner;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.ReleaseMessage;
import com.provena.release.service.ReceiveReleaseService;
import com.provena.spec.SpecJson;
import com.provena.studio.release.client.RunSideClient;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.model.ReleaseTask;
import com.provena.studio.release.model.RunningEvaluation;
import com.provena.studio.release.repository.EvaluationWatchRepository;
import com.provena.studio.release.repository.VersionRepository;
import com.provena.studio.release.rules.ReleaseRules;
import com.provena.studio.release.rules.ReleaseRules.Verdict;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Starts evaluations, waits for their results, and lets the release gate decide. */
@Service
public class FollowEvaluationsService {

  private static final Logger log = LoggerFactory.getLogger(FollowEvaluationsService.class);

  private final EvaluationWatchRepository evaluationWatchRepository;
  private final VersionRepository versionRepository;
  private final TenantSession tenantSession;
  private final RunSideClient runSideClient;
  private final TextSigner textSigner;

  public FollowEvaluationsService(
      EvaluationWatchRepository evaluationWatchRepository,
      VersionRepository versionRepository,
      TenantSession tenantSession,
      RunSideClient runSideClient,
      TextSigner textSigner) {
    this.evaluationWatchRepository = evaluationWatchRepository;
    this.versionRepository = versionRepository;
    this.tenantSession = tenantSession;
    this.runSideClient = runSideClient;
    this.textSigner = textSigner;
  }

  @Scheduled(fixedDelay = 1000)
  public void followAll() {
    for (RunningEvaluation evaluation : evaluationWatchRepository.findAll(100)) {
      try {
        follow(evaluation);
      } catch (RuntimeException failure) {
        log.warn("Evaluation {} could not be followed yet", evaluation.evaluationId(), failure);
      }
    }
  }

  private void follow(RunningEvaluation evaluation) {
    UUID tenantId = evaluation.tenantId();
    Caller studio = Caller.service(tenantId, "studio-api");
    Optional<AgentVersion> version =
        tenantSession.inTransaction(
            tenantId,
            () -> versionRepository.find(tenantId, evaluation.agentId(), evaluation.version()));
    if (version.isEmpty() || version.get().status() != AgentVersion.Status.TESTING) {
      evaluationWatchRepository.remove(evaluation.evaluationId());
      return;
    }
    Optional<EvaluationReport> report = readReport(studio, evaluation.evaluationId());
    if (report.isEmpty()) {
      start(studio, version.get());
    } else if (report.get().isFinished()) {
      decide(evaluation, version.get(), report.get());
    }
  }

  private Optional<EvaluationReport> readReport(Caller studio, UUID evaluationId) {
    try {
      return Optional.of(runSideClient.readReport(studio, evaluationId));
    } catch (RemoteCallException failure) {
      if (failure.status() == HttpStatus.NOT_FOUND) {
        return Optional.empty();
      }
      throw failure;
    }
  }

  /**
   * Every step here can be repeated: the run side knows the version and the evaluation by their
   * IDs.
   */
  private void start(Caller studio, AgentVersion version) {
    String purpose = ReceiveReleaseService.purposeFor(studio.tenantId(), ReleaseMessage.TEST);
    SignedText signed = textSigner.sign(purpose, SpecJson.write(version.bundle()));
    ReleaseMessage message = new ReleaseMessage(signed, ReleaseMessage.TEST, null);
    for (ReleaseTask.Target target : ReleaseTask.Target.values()) {
      runSideClient.send(studio, target, message);
    }
    runSideClient.startEvaluation(
        studio,
        new EvaluationRequest(
            version.evaluationId(),
            version.bundle().agentId(),
            version.bundle().version(),
            version.bundle().spec().release().runsPerCase(),
            version.cases()));
  }

  private void decide(RunningEvaluation evaluation, AgentVersion version, EvaluationReport report) {
    Verdict verdict = ReleaseRules.decide(version.bundle().spec(), version.cases(), report);
    tenantSession.inTransaction(
        evaluation.tenantId(),
        () -> {
          versionRepository.saveResult(evaluation.tenantId(), evaluation, report, verdict);
          evaluationWatchRepository.remove(evaluation.evaluationId());
        });
  }
}
