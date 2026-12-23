package com.provena.runtime.run.service;

import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.TeamCase;
import com.provena.runtime.run.model.TeamMessage;
import com.provena.runtime.run.model.TeamMessageView;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.repository.TeamMessageRepository;
import com.provena.runtime.run.rules.TalkRules;
import com.provena.spec.AgentSpec;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Carries messages between the agents of a case, and keeps every one of them. */
@Service
public class TeamTalkService {

  private static final int MOST_REMEMBERED = 20;

  private final TeamMessageRepository messageRepository;
  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final RunNotesService runNotesService;
  private final TenantSession tenantSession;

  public TeamTalkService(
      TeamMessageRepository messageRepository,
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      RunNotesService runNotesService,
      TenantSession tenantSession) {
    this.messageRepository = messageRepository;
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.runNotesService = runNotesService;
    this.tenantSession = tenantSession;
  }

  /** Why the agent may not send this message, or nothing if it may. */
  public Optional<String> refusal(ToolAsk ask) {
    RunPlan plan = ask.plan();
    TeamCase teamCase = plan.teamCase();
    if (teamCase == null) {
      return Optional.of("You work alone here, so there is nobody to talk to");
    }
    AgentSpec team = findAgentService.masterOf(plan).orElseThrow();
    Optional<String> refusal = TalkRules.refusal(team, nameOf(plan), ask);
    return refusal.isPresent()
        ? refusal
        : tooMany(plan.tenantId(), teamCase.runId(), ask.messageId());
  }

  /** The limit of messages counts for the whole case, however its agents share the work. */
  public Optional<String> tooMany(UUID tenantId, UUID caseRunId, UUID messageId) {
    int others =
        tenantSession.inTransaction(
            tenantId, () -> messageRepository.countOthers(tenantId, caseRunId, messageId));
    return others >= TalkRules.MOST_MESSAGES
        ? Optional.of("This case has reached its limit of " + TalkRules.MOST_MESSAGES + " messages")
        : Optional.empty();
  }

  public void save(UUID tenantId, TeamMessage message) {
    tenantSession.inTransaction(tenantId, () -> messageRepository.save(tenantId, message));
  }

  public void saveAnswer(ToolAsk ask, String text, boolean isGood) {
    UUID tenantId = ask.plan().tenantId();
    ContentRef answer =
        contentService.saveText(
            ask.plan(), RunContentService.nameOf(ask.callId()) + "-reply", text);
    TeamMessage.Status status = isGood ? TeamMessage.Status.ANSWERED : TeamMessage.Status.FAILED;
    tenantSession.inTransaction(
        tenantId, () -> messageRepository.saveAnswer(tenantId, ask.messageId(), answer, status));
  }

  /** Leaves a note. The colleague reads it before its next step in this case. */
  public ToolStep tell(ToolAsk ask) {
    Optional<String> refusal = refusal(ask);
    if (refusal.isPresent()) {
      return runNotesService.saveRefusal(ask, refusal.get());
    }
    RunPlan plan = ask.plan();
    String name = RunContentService.nameOf(ask.callId());
    String to = ask.partner();
    ContentRef text =
        contentService.saveText(
            plan, name + "-note", String.valueOf(ask.arguments().get("message")));
    TeamCase own = plan.teamCase();
    TeamCase note = new TeamCase(own.runId(), TeamMessage.Kind.NOTE, nameOf(plan), List.of());
    save(plan.tenantId(), TeamMessage.open(ask, note, text));
    ContentRef said =
        contentService.saveToolMessage(
            ask, "Left for " + to + ", who reads it before the next step in this case.", false);
    recordStepService.record(plan.tenantId(), noteStep(ask, name, said));
    return new ToolStep(ToolOutcome.Status.FINISHED, said, null, null, false, null, 0, null);
  }

  /** New notes for this agent as one message for its model, or nothing. */
  public @Nullable ContentRef takeNews(RunPlan plan, String stepKey) {
    UUID tenantId = plan.tenantId();
    UUID caseRunId = plan.teamCase().runId();
    String readBy = plan.runId() + ":" + stepKey;
    List<TeamMessage> notes =
        tenantSession.inTransaction(
            tenantId, () -> messageRepository.takeNotes(tenantId, caseRunId, nameOf(plan), readBy));
    if (notes.isEmpty()) {
      return null;
    }
    List<String> lines =
        notes.stream()
            .map(note -> "- " + note.from() + ": " + contentService.load(tenantId, note.text()))
            .toList();
    return runNotesService.saveInstruction(plan, stepKey + "-news", TalkRules.news(lines));
  }

  /** What this agent said and heard before in the case, but never what others said among them. */
  public String earlier(RunPlan plan) {
    UUID tenantId = plan.tenantId();
    String me = nameOf(plan);
    List<TeamMessage> mine =
        findAll(tenantId, plan.teamCase().runId()).stream()
            .filter(message -> message.from().equals(me) || message.to().equals(me))
            .filter(message -> message.answeredAt() != null)
            .toList();
    return mine.stream()
        .skip(Math.max(0, mine.size() - MOST_REMEMBERED))
        .map(message -> remember(tenantId, message, me))
        .collect(Collectors.joining("\n"));
  }

  public List<TeamMessageView> show(UUID tenantId, UUID caseRunId) {
    return findAll(tenantId, caseRunId).stream()
        .map(message ->
            new TeamMessageView(
                message.messageId(),
                message.kind(),
                message.from(),
                message.to(),
                message.fromRunId(),
                message.toRunId(),
                contentService.load(tenantId, message.text()),
                message.answer() == null ? null : contentService.load(tenantId, message.answer()),
                message.status(),
                message.sentAt(),
                message.answeredAt()))
        .toList();
  }

  private String nameOf(RunPlan plan) {
    return findAgentService.bundleOf(plan).spec().id();
  }

  private List<TeamMessage> findAll(UUID tenantId, UUID caseRunId) {
    return tenantSession.inTransaction(
        tenantId, () -> messageRepository.findAll(tenantId, caseRunId));
  }

  private String remember(UUID tenantId, TeamMessage message, String me) {
    String answer = message.answer() == null ? "" : contentService.load(tenantId, message.answer());
    return TalkRules.remember(message, me, contentService.load(tenantId, message.text()), answer);
  }

  private StepRow noteStep(ToolAsk ask, String name, ContentRef said) {
    return new StepRow(
        ask.plan().runId(),
        name,
        StepSummary.StepKind.NOTE,
        ask.partner(),
        "finished",
        contentService.saveText(ask.plan(), name + "-input", SpecJson.write(ask.arguments())),
        said,
        0,
        BigDecimal.ZERO,
        0);
  }
}
