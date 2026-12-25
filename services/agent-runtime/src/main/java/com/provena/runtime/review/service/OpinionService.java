package com.provena.runtime.review.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.review.model.Opinion;
import com.provena.runtime.review.model.PersonOpinion;
import com.provena.runtime.review.model.RunOpinions;
import com.provena.runtime.review.repository.OpinionRepository;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.service.ReadRunsService;
import com.provena.spec.RunMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Keeps what people think of a run. */
@Service
public class OpinionService {

  private final ReadRunsService readRunsService;
  private final OpinionRepository opinionRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public OpinionService(
      ReadRunsService readRunsService,
      OpinionRepository opinionRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.readRunsService = readRunsService;
    this.opinionRepository = opinionRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  /** Everybody who sees the run may say if it helped. */
  public void giveThumb(Caller caller, UUID runId, Opinion opinion) {
    RunRow run = requireRealRun(caller, runId);
    tenantSession.inTransaction(
        caller.tenantId(), () -> opinionRepository.saveThumb(caller, run, opinion));
  }

  /** A review takes the run off the list, so the audit log keeps who decided. */
  public void review(Caller caller, UUID runId, Opinion opinion) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    RunRow run = requireRealRun(caller, runId);
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> {
          opinionRepository.saveReview(caller, run, opinion);
          auditRepository.add(
              caller, "run.review", runId.toString(), Map.of("isGood", opinion.isGood()));
        });
  }

  public RunOpinions read(Caller caller, UUID runId) {
    readRunsService.requireVisible(caller, runId);
    UUID tenantId = caller.tenantId();
    return tenantSession.inTransaction(
        tenantId,
        () -> {
          List<PersonOpinion> thumbs = opinionRepository.findThumbs(tenantId, runId);
          PersonOpinion mine =
              thumbs.stream()
                  .filter(thumb -> thumb.userId().equals(caller.userId()))
                  .findFirst()
                  .orElse(null);
          return new RunOpinions(
              mine, thumbs, opinionRepository.findReview(tenantId, runId).orElse(null));
        });
  }

  /** Tests have fixed checks, and opinions about them would mix up the numbers of real work. */
  private RunRow requireRealRun(Caller caller, UUID runId) {
    RunRow run = readRunsService.requireVisible(caller, runId);
    if (run.mode() == RunMode.TEST || run.mode() == RunMode.TRIAL) {
      throw new ConflictException("not_a_real_run", "This was a test and not a real run");
    }
    return run;
  }
}
