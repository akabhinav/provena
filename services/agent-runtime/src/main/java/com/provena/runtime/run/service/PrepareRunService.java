package com.provena.runtime.run.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.live.model.LiveEvent;
import com.provena.runtime.memory.model.MemoryView;
import com.provena.runtime.memory.rules.MemoryRules;
import com.provena.runtime.memory.service.RememberService;
import com.provena.runtime.run.model.RunFilter;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.rules.InputRules;
import com.provena.runtime.run.rules.PromptRules;
import com.provena.runtime.run.rules.TalkRules;
import com.provena.spec.AgentBundle;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

/** Collects what a run needs before its first step. */
@Service
public class PrepareRunService {

  private static final int EARLIER_TURNS = 20;

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final TeamTalkService talkService;
  private final RememberService rememberService;
  private final RunRepository runRepository;
  private final TenantSession tenantSession;
  private final LiveEvents liveEvents;

  public PrepareRunService(
      FindAgentService findAgentService,
      RunContentService contentService,
      TeamTalkService talkService,
      RememberService rememberService,
      RunRepository runRepository,
      TenantSession tenantSession,
      LiveEvents liveEvents) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.talkService = talkService;
    this.rememberService = rememberService;
    this.runRepository = runRepository;
    this.tenantSession = tenantSession;
    this.liveEvents = liveEvents;
  }

  public RunSetup prepare(RunPlan plan) {
    AgentBundle bundle = findAgentService.bundleOf(plan);
    String input = contentService.load(plan.tenantId(), plan.input());
    List<RunRow> earlierTurns = earlierTurns(plan);
    List<ContentRef> messages = new ArrayList<>(copyMessages(plan, earlierTurns));
    List<MemoryView> memories = rememberService.recall(plan, bundle.spec(), input);
    if (!memories.isEmpty()) {
      messages.add(
          contentService.saveMessage(plan, "memory", user(MemoryRules.introduce(memories))));
    }
    boolean isOutsideText =
        plan.input().isOutsideText() || InputRules.looksLikeAnAttack(bundle.spec(), input);
    String text = isOutsideText ? PromptRules.frameOutsideText(input) : input;
    String earlier = plan.teamCase() == null ? "" : talkService.earlier(plan);
    String asked =
        plan.teamCase() == null ? text : TalkRules.introduce(plan.teamCase(), earlier, text);
    messages.add(contentService.saveMessage(plan, "input", user(asked)));
    tenantSession.inTransaction(
        plan.tenantId(),
        () -> runRepository.setStatus(plan.tenantId(), plan.runId(), RunStatus.RUNNING));
    liveEvents.publish(
        plan.runId(),
        new LiveEvent(LiveEvent.Type.STATUS, "status", "Started", RunStatus.RUNNING.name(), null));
    // What an earlier turn read is still in the conversation, and so is any trick in it.
    boolean hasOutsideText =
        isOutsideText
            || !earlier.isEmpty()
            || memories.stream().anyMatch(memory -> !memory.isTrusted())
            || earlierTurns.stream().anyMatch(PrepareRunService::hasOutsideText);
    return new RunSetup(bundle, messages, hasOutsideText);
  }

  /** A fixed workflow can use the fields of a JSON input. Any other text becomes one field. */
  public Map<String, Object> readInput(RunPlan plan) {
    String input = contentService.load(plan.tenantId(), plan.input());
    try {
      return SpecJson.readValues(input);
    } catch (JacksonException notJson) {
      return Map.of("text", input);
    }
  }

  private List<RunRow> earlierTurns(RunPlan plan) {
    if (plan.conversationId() == null) {
      return List.of();
    }
    RunFilter sameConversation =
        new RunFilter(
            plan.agentId(),
            RunStatus.FINISHED,
            plan.conversationId(),
            plan.caller().userId(),
            null,
            EARLIER_TURNS);
    return tenantSession
        .inTransaction(
            plan.tenantId(), () -> runRepository.findAll(plan.tenantId(), sameConversation))
        .reversed();
  }

  private static boolean hasOutsideText(RunRow turn) {
    return turn.input().isOutsideText() || (turn.answer() != null && turn.answer().isOutsideText());
  }

  private List<ContentRef> copyMessages(RunPlan plan, List<RunRow> turns) {
    List<ContentRef> messages = new ArrayList<>();
    for (RunRow turn : turns) {
      String name = "turn-" + turn.runId();
      String input = contentService.load(plan.tenantId(), turn.input());
      String asked = turn.input().isOutsideText() ? PromptRules.frameOutsideText(input) : input;
      String answered = contentService.load(plan.tenantId(), turn.answer());
      messages.add(contentService.saveMessage(plan, name + "-asked", user(asked)));
      messages.add(
          contentService.saveMessage(
              plan,
              name + "-answered",
              new ChatMessage(ChatMessage.Role.ASSISTANT, answered, List.of(), null)));
    }
    return messages;
  }

  private ChatMessage user(String text) {
    return new ChatMessage(ChatMessage.Role.USER, text, List.of(), null);
  }
}
