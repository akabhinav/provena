package com.provena.runtime.watch.service;

import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.run.service.StartRunService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Starts a watcher's run and gives it what it found last time, so it reports only what is new. */
@Service
public class StartWatchService {

  private final StartRunService startRunService;
  private final RunRepository runRepository;
  private final RunContentService contentService;
  private final TenantSession tenantSession;

  public StartWatchService(
      StartRunService startRunService,
      RunRepository runRepository,
      RunContentService contentService,
      TenantSession tenantSession) {
    this.startRunService = startRunService;
    this.runRepository = runRepository;
    this.contentService = contentService;
    this.tenantSession = tenantSession;
  }

  public void start(UUID tenantId, UUID agentId, String eventKey) {
    Optional<ContentRef> lastAnswer =
        tenantSession
            .inTransaction(
                tenantId,
                () -> runRepository.findLastFinished(tenantId, agentId, RunOrigin.SCHEDULE))
            .map(RunRow::answer);
    String input =
        "It is "
            + Instant.now().truncatedTo(ChronoUnit.MINUTES)
            + ".\nWhat you found last time:\n"
            + lastAnswer
                .map(answer -> contentService.load(tenantId, answer))
                .orElse("This is the first check.");
    boolean isOutsideText = lastAnswer.map(ContentRef::isOutsideText).orElse(false);
    NewRun run =
        new NewRun(agentId, RunOrigin.SCHEDULE, eventKey, input, isOutsideText, false, null, null);
    startRunService.start(Caller.service(tenantId, "schedule"), run);
  }
}
