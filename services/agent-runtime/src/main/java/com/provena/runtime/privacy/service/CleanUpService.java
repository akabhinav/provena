package com.provena.runtime.privacy.service;

import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.privacy.model.Erasure;
import com.provena.runtime.privacy.model.KeepRule;
import com.provena.runtime.privacy.repository.ErasureRepository;
import com.provena.runtime.privacy.repository.ForgetRepository;
import com.provena.runtime.privacy.repository.KeepRuleRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Works in small steps, so that it never disturbs the agents at work. */
@Service
public class CleanUpService {

  private static final Logger log = LoggerFactory.getLogger(CleanUpService.class);
  private static final int RUNS_AT_ONCE = 100;
  private static final int MOST_STEPS = 50;

  private final KeepRuleRepository keepRuleRepository;
  private final ErasureRepository erasureRepository;
  private final ForgetRepository forgetRepository;
  private final ForgetRunsService forgetRunsService;
  private final TenantSession tenantSession;

  public CleanUpService(
      KeepRuleRepository keepRuleRepository,
      ErasureRepository erasureRepository,
      ForgetRepository forgetRepository,
      ForgetRunsService forgetRunsService,
      TenantSession tenantSession) {
    this.keepRuleRepository = keepRuleRepository;
    this.erasureRepository = erasureRepository;
    this.forgetRepository = forgetRepository;
    this.forgetRunsService = forgetRunsService;
    this.tenantSession = tenantSession;
  }

  @Scheduled(initialDelay = 10, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
  public void deleteOldRuns() {
    for (KeepRule rule : keepRuleRepository.findAll()) {
      try {
        deleteOldRuns(rule);
      } catch (RuntimeException failure) {
        log.warn("The old runs of {} could not be deleted yet", rule.tenantId(), failure);
      }
    }
  }

  @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.SECONDS)
  public void erasePeople() {
    for (Erasure erasure : erasureRepository.findOpen(20)) {
      try {
        erase(erasure);
      } catch (RuntimeException failure) {
        log.warn("Erasure {} is not finished yet", erasure.erasureId(), failure);
      }
    }
  }

  private void deleteOldRuns(KeepRule rule) {
    UUID tenantId = rule.tenantId();
    Instant oldest = Instant.now().minus(Duration.ofDays(rule.keepDays()));
    for (int step = 0; step < MOST_STEPS; step++) {
      List<UUID> old =
          tenantSession.inTransaction(
              tenantId, () -> forgetRepository.findOlderThan(tenantId, oldest, RUNS_AT_ONCE));
      if (old.isEmpty()) {
        return;
      }
      forgetRunsService.forget(tenantId, old, false);
    }
  }

  private void erase(Erasure erasure) {
    UUID tenantId = erasure.tenantId();
    List<UUID> runs =
        tenantSession.inTransaction(
            tenantId,
            () -> forgetRepository.findOfPerson(tenantId, erasure.userId(), RUNS_AT_ONCE));
    if (!runs.isEmpty()) {
      forgetRunsService.forget(tenantId, runs, true);
      erasureRepository.countRuns(erasure, runs.size());
      return;
    }
    tenantSession.inTransaction(
        tenantId,
        () -> {
          forgetRepository.deleteTracesOf(tenantId, erasure.userId());
          if (!forgetRepository.hasRuns(tenantId, erasure.userId())) {
            erasureRepository.finish(erasure);
          }
        });
  }
}
