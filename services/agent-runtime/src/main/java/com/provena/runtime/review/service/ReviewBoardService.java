package com.provena.runtime.review.service;

import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.quality.service.ScoreRunService;
import com.provena.runtime.review.model.Agreement;
import com.provena.runtime.review.model.PersonOpinion;
import com.provena.runtime.review.model.ReviewBoard;
import com.provena.runtime.review.model.ReviewItem;
import com.provena.runtime.review.model.Thumbs;
import com.provena.runtime.review.model.WaitingRun;
import com.provena.runtime.review.repository.OpinionRepository;
import com.provena.runtime.review.repository.ReviewRepository;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.RunContentService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Shows what people think of an agent, and which runs need a look. */
@Service
public class ReviewBoardService {

  private static final Duration LOOK_BACK = Duration.ofDays(30);

  private final ReviewRepository reviewRepository;
  private final OpinionRepository opinionRepository;
  private final RunRepository runRepository;
  private final ScoreRunService scoreRunService;
  private final RunContentService contentService;
  private final TenantSession tenantSession;

  public ReviewBoardService(
      ReviewRepository reviewRepository,
      OpinionRepository opinionRepository,
      RunRepository runRepository,
      ScoreRunService scoreRunService,
      RunContentService contentService,
      TenantSession tenantSession) {
    this.reviewRepository = reviewRepository;
    this.opinionRepository = opinionRepository;
    this.runRepository = runRepository;
    this.scoreRunService = scoreRunService;
    this.contentService = contentService;
    this.tenantSession = tenantSession;
  }

  public ReviewBoard read(Caller caller, UUID agentId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    Instant from = Instant.now().minus(LOOK_BACK);
    List<WaitingRun> waiting =
        tenantSession.inTransaction(
            tenantId, () -> reviewRepository.findWaiting(tenantId, agentId, from));
    Agreement agreement =
        tenantSession.inTransaction(
            tenantId, () -> reviewRepository.countAgreement(tenantId, agentId, from));
    Thumbs thumbs =
        tenantSession.inTransaction(
            tenantId, () -> reviewRepository.countThumbs(tenantId, agentId, from));
    return new ReviewBoard(
        thumbs.up(),
        thumbs.down(),
        agreement,
        waiting.stream().flatMap(run -> itemFor(tenantId, run).stream()).toList());
  }

  private Optional<ReviewItem> itemFor(UUID tenantId, WaitingRun waiting) {
    UUID runId = waiting.runId();
    List<PersonOpinion> thumbs =
        tenantSession.inTransaction(tenantId, () -> opinionRepository.findThumbs(tenantId, runId));
    return tenantSession
        .inTransaction(tenantId, () -> runRepository.find(tenantId, runId))
        .map(run ->
            new ReviewItem(
                runId,
                run.version(),
                run.createdAt(),
                waiting.reason(),
                contentService.load(tenantId, run.input()),
                run.answer() == null ? run.reason() : contentService.load(tenantId, run.answer()),
                scoreRunService.scoresOf(tenantId, runId),
                thumbs));
  }
}
