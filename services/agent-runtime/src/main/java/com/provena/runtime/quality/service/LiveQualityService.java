package com.provena.runtime.quality.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.quality.model.LiveCheck;
import com.provena.runtime.quality.model.LiveQuality;
import com.provena.runtime.quality.repository.LiveCheckRepository;
import com.provena.runtime.quality.repository.LiveScoreRepository;
import com.provena.runtime.quality.repository.QualityAlertRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Shows how an agent does in real work, and lets people choose how closely the judge looks. */
@Service
public class LiveQualityService {

  private static final int MOST_DAYS = 90;

  private final LiveCheckRepository liveCheckRepository;
  private final LiveScoreRepository liveScoreRepository;
  private final QualityAlertRepository qualityAlertRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public LiveQualityService(
      LiveCheckRepository liveCheckRepository,
      LiveScoreRepository liveScoreRepository,
      QualityAlertRepository qualityAlertRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.liveCheckRepository = liveCheckRepository;
    this.liveScoreRepository = liveScoreRepository;
    this.qualityAlertRepository = qualityAlertRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public LiveQuality read(Caller caller, UUID agentId, int days) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    Instant from = Instant.now().minus(Duration.ofDays(Math.clamp(days, 1, MOST_DAYS)));
    return tenantSession.inTransaction(
        tenantId,
        () ->
            new LiveQuality(
                liveCheckRepository.find(tenantId, agentId),
                liveScoreRepository.sumUp(tenantId, agentId, from),
                liveScoreRepository.countByDay(tenantId, agentId, from)));
  }

  /** Without a limit, or without measured runs, nothing could end an open alert. So it ends now. */
  public void save(Caller caller, UUID agentId, LiveCheck check) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    Map<String, Object> details = new HashMap<>(Map.of("share", check.share()));
    if (check.alertBelow() != null) {
      details.put("alertBelow", check.alertBelow());
    }
    tenantSession.inTransaction(
        tenantId,
        () -> {
          liveCheckRepository.save(tenantId, agentId, check, caller.userId());
          if (check.share() == 0 || check.alertBelow() == null) {
            qualityAlertRepository.close(tenantId, agentId, null);
          }
          auditRepository.add(caller, "quality.change", agentId.toString(), details);
        });
  }
}
