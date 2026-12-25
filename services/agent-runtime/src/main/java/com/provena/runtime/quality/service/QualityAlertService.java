package com.provena.runtime.quality.service;

import com.provena.platform.security.Caller;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.notice.model.Notice;
import com.provena.runtime.notice.service.NotifyService;
import com.provena.runtime.quality.model.LiveCheck;
import com.provena.runtime.quality.model.QualityAlert;
import com.provena.runtime.quality.model.RecentScore;
import com.provena.runtime.quality.repository.LiveScoreRepository;
import com.provena.runtime.quality.repository.QualityAlertRepository;
import com.provena.runtime.quality.rules.AlertRules;
import com.provena.runtime.quality.rules.QualityRules;
import com.provena.runtime.run.model.RunRow;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Tells builders and managers once when an agent gets worse in real work. */
@Service
public class QualityAlertService {

  private final LiveScoreRepository liveScoreRepository;
  private final QualityAlertRepository qualityAlertRepository;
  private final NotifyService notifyService;
  private final TenantSession tenantSession;

  public QualityAlertService(
      LiveScoreRepository liveScoreRepository,
      QualityAlertRepository qualityAlertRepository,
      NotifyService notifyService,
      TenantSession tenantSession) {
    this.liveScoreRepository = liveScoreRepository;
    this.qualityAlertRepository = qualityAlertRepository;
    this.notifyService = notifyService;
    this.tenantSession = tenantSession;
  }

  /** Looks at the newest runs after each measured one. */
  void look(UUID tenantId, RunRow run, LiveCheck check) {
    List<QualityAlert> opened =
        tenantSession.inTransaction(tenantId, () -> update(tenantId, run, check));
    for (QualityAlert alert : opened) {
      Notice notice = noticeFor(alert);
      notifyService.notifyRole(tenantId, Roles.BUILDER, notice);
      notifyService.notifyRole(tenantId, Roles.MANAGER, notice);
    }
  }

  /** All agents that need a look, for the home page. */
  public List<QualityAlert> findOpen(Caller caller) {
    UUID tenantId = caller.tenantId();
    return caller.hasRole(Roles.BUILDER)
            || caller.hasRole(Roles.MANAGER)
            || caller.hasRole(Roles.ADMIN)
        ? tenantSession.inTransaction(tenantId, () -> qualityAlertRepository.findOpen(tenantId))
        : List.of();
  }

  private List<QualityAlert> update(UUID tenantId, RunRow run, LiveCheck check) {
    List<RecentScore> recent =
        liveScoreRepository.findNewest(
            tenantId, run.agentId(), run.version(), AlertRules.RUNS_THAT_COUNT);
    AlertRules.goodAgain(check, recent)
        .forEach(score -> qualityAlertRepository.close(tenantId, run.agentId(), score.metric()));
    return AlertRules.tooLow(check, recent).stream()
        .map(score -> alertFor(run, check, score))
        .filter(alert -> qualityAlertRepository.open(tenantId, alert))
        .toList();
  }

  private static QualityAlert alertFor(RunRow run, LiveCheck check, RecentScore score) {
    return new QualityAlert(
        UUID.randomUUID(),
        run.agentId(),
        run.agentName(),
        score.metric(),
        score.average(),
        check.alertBelow() == null ? 0 : check.alertBelow(),
        Instant.now(),
        null);
  }

  private static Notice noticeFor(QualityAlert alert) {
    String metric = QualityRules.nameOf(alert.metric());
    return new Notice(
        alert.agentName() + " got worse",
        "%s is at %d of 100 in its newest runs. You asked to know below %d."
            .formatted(
                metric,
                QualityRules.pointsOf(alert.average()),
                QualityRules.pointsOf(alert.alertBelow())),
        "/agents/" + alert.agentId() + "/quality/real-runs");
  }
}
