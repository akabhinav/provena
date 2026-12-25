package com.provena.runtime.run.service;

import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary.StepKind;
import com.provena.runtime.run.repository.StepRepository;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Tells what an agent and its team did, step by step, in a text that a judge can read. */
@Service
public class RunStoryService {

  private static final int LONGEST_PART = 3_000;
  private static final int LONGEST_STORY = 40_000;

  private final StepRepository stepRepository;
  private final RunContentService contentService;
  private final TenantSession tenantSession;

  public RunStoryService(
      StepRepository stepRepository,
      RunContentService contentService,
      TenantSession tenantSession) {
    this.stepRepository = stepRepository;
    this.contentService = contentService;
    this.tenantSession = tenantSession;
  }

  /**
   * The thoughts of the model are left out. The judge looks at what was done and what came back.
   */
  public String tell(UUID tenantId, UUID runId) {
    List<StepRow> steps =
        tenantSession.inTransaction(tenantId, () -> stepRepository.findRowsOfTeam(tenantId, runId));
    StringBuilder story = new StringBuilder();
    int number = 0;
    for (StepRow step : steps) {
      if (step.kind() == StepKind.MODEL) {
        continue;
      }
      number++;
      story.append("Step %d: %s, %s%n".formatted(number, step.title(), step.status()));
      story.append("Values: ").append(partOf(tenantId, step.input())).append('\n');
      story.append("Result: ").append(partOf(tenantId, step.output())).append("\n\n");
    }
    return number == 0 ? "No steps" : cut(story.toString(), LONGEST_STORY);
  }

  private String partOf(UUID tenantId, @Nullable ContentRef ref) {
    return ref == null ? "none" : cut(contentService.load(tenantId, ref), LONGEST_PART);
  }

  private static String cut(String text, int longest) {
    return text.length() > longest ? text.substring(0, longest) + " [cut off here]" : text;
  }
}
