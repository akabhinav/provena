package com.provena.runtime.memory.service;

import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.memory.model.AgentMemory;
import com.provena.runtime.memory.model.MemoryView;
import com.provena.runtime.memory.model.Reader;
import com.provena.runtime.memory.repository.MemoryRepository;
import com.provena.runtime.memory.rules.MemoryRules;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.rules.OutputRules;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.runtime.run.service.RecordStepService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.run.service.RunNotesService;
import com.provena.spec.AgentSpec;
import com.provena.spec.Memory;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Lets agents remember. A test run neither reads nor changes the memory. A trial only reads it. */
@Service
public class RememberService {

  private final MemoryStore memoryStore;
  private final MemoryRepository memoryRepository;
  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final RunNotesService runNotesService;
  private final TenantSession tenantSession;

  public RememberService(
      MemoryStore memoryStore,
      MemoryRepository memoryRepository,
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      RunNotesService runNotesService,
      TenantSession tenantSession) {
    this.memoryStore = memoryStore;
    this.memoryRepository = memoryRepository;
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.runNotesService = runNotesService;
    this.tenantSession = tenantSession;
  }

  /** What helps with this task, or nothing if the agent has no memory. */
  public List<MemoryView> recall(RunPlan plan, AgentSpec spec, String task) {
    return spec.memory() == null || plan.isTest()
        ? List.of()
        : MemoryRules.forTask(readable(plan, spec.memory()), task);
  }

  public ToolStep use(ToolAsk ask) {
    AgentSpec spec = findAgentService.bundleOf(ask.plan()).spec();
    if (spec.memory() == null) {
      return runNotesService.saveRefusal(ask, "This agent has no memory");
    }
    return switch (ask.tool()) {
      case MemoryRules.SAVE -> save(ask, spec);
      case MemoryRules.FORGET -> forget(ask);
      default -> search(ask, spec.memory());
    };
  }

  /** The platform writes down each case itself, so no agent can leave out how it ended. */
  public void saveCase(RunPlan plan, RunResult result) {
    AgentSpec spec = findAgentService.bundleOf(plan).spec();
    if (spec.memory() == null || plan.isPractice() || !spec.memory().has(Memory.Kind.CASES)) {
      return;
    }
    UUID tenantId = plan.tenantId();
    boolean isFinished = result.status() == RunStatus.FINISHED && result.answer() != null;
    String ending =
        isFinished
            ? contentService.load(tenantId, result.answer())
            : String.valueOf(result.reason());
    String text =
        MemoryRules.caseText(
            contentService.load(tenantId, plan.input()),
            isFinished ? "Answer" : "It did not finish",
            ending);
    boolean isFromOutside =
        plan.input().isOutsideText() || !isFinished || result.answer().isOutsideText();
    memoryStore.save(
        tenantId,
        memory(plan, spec, new Entry(plan.runId(), Memory.Kind.CASES, text, isFromOutside)));
  }

  private ToolStep save(ToolAsk ask, AgentSpec spec) {
    RunPlan plan = ask.plan();
    Memory.Kind kind = MemoryRules.kindOf(ask.arguments().get("kind"));
    String text = String.valueOf(ask.arguments().getOrDefault("text", "")).strip();
    Optional<String> refusal =
        MemoryRules.refusal(spec.memory(), kind, text, plan.isForUser() || plan.isPractice());
    if (refusal.isPresent()) {
      return runNotesService.saveRefusal(ask, refusal.get());
    }
    if (!plan.isPractice() && isNew(plan, spec.memory(), text)) {
      Entry entry = new Entry(ask.messageId(), kind, text, ask.hasReadOutsideText());
      if (!memoryStore.save(plan.tenantId(), memory(plan, spec, entry))) {
        return runNotesService.saveRefusal(
            ask, "Your memory is full. Forget something that is out of date first");
      }
    }
    return done(ask, "Saved for later.", Map.of("saved", true), false);
  }

  private ToolStep search(ToolAsk ask, Memory memory) {
    RunPlan plan = ask.plan();
    Object prepared = plan.isTest() ? preparedAnswer(ask) : null;
    if (prepared != null) {
      return done(ask, SpecJson.write(prepared), prepared, false);
    }
    String query = String.valueOf(ask.arguments().getOrDefault("query", ""));
    List<MemoryView> found =
        plan.isTest() ? List.of() : MemoryRules.search(readable(plan, memory), query);
    List<Map<String, Object>> memories =
        found.stream()
            .map(one -> Map.<String, Object>of("memory_id", one.memoryId(), "text", one.text()))
            .toList();
    Map<String, Object> result = Map.of("memories", memories, "count", memories.size());
    boolean isOpen = found.stream().anyMatch(one -> !one.isTrusted());
    String text = found.isEmpty() ? "You remember nothing about this." : SpecJson.write(result);
    return done(ask, text, result, isOpen);
  }

  /** An agent may drop what it wrote itself, but not what a person wrote or confirmed. */
  private ToolStep forget(ToolAsk ask) {
    RunPlan plan = ask.plan();
    if (plan.isPractice()) {
      return done(ask, "Forgotten.", Map.of("forgotten", true), false);
    }
    UUID tenantId = plan.tenantId();
    Optional<AgentMemory> memory =
        idIn(ask.arguments().get("memory_id"))
            .flatMap(id -> memoryStore.find(tenantId, id))
            .filter(found -> found.agentId().equals(plan.agentId()))
            .filter(found -> found.owner() == null || found.owner().equals(ownerOf(plan)));
    if (memory.isEmpty()) {
      return runNotesService.saveRefusal(ask, "You have no memory with this ID");
    }
    if (memory.get().runId() == null || memory.get().confirmedBy() != null) {
      return runNotesService.saveRefusal(ask, "A person wrote or confirmed this, so it stays");
    }
    tenantSession.inTransaction(
        tenantId, () -> memoryRepository.delete(tenantId, memory.get().memoryId()));
    return done(ask, "Forgotten.", Map.of("forgotten", true), false);
  }

  private boolean isNew(RunPlan plan, Memory memory, String text) {
    return readable(plan, memory).stream().noneMatch(known -> known.text().equalsIgnoreCase(text));
  }

  private List<MemoryView> readable(RunPlan plan, Memory memory) {
    Reader reader =
        new Reader(plan.tenantId(), plan.agentId(), ownerOf(plan), true, memory.shared());
    return memoryStore.readFor(reader).stream().filter(one -> memory.has(one.kind())).toList();
  }

  private AgentMemory memory(RunPlan plan, AgentSpec spec, Entry entry) {
    Memory memory = spec.memory();
    Instant now = Instant.now();
    String owner = ownerOf(plan);
    boolean isShared = memory.shared() && owner == null && entry.kind() != Memory.Kind.CASES;
    String text = OutputRules.clean(spec, entry.text());
    return new AgentMemory(
        entry.memoryId(),
        plan.agentId(),
        spec.name(),
        entry.kind(),
        owner,
        isShared,
        entry.isFromOutside(),
        memoryStore.lock(plan.tenantId(), text),
        plan.runId(),
        null,
        now,
        memory.keepDays() == null ? null : now.plus(Duration.ofDays(memory.keepDays())));
  }

  /** What one person says to an agent must never come up in the runs of another person. */
  private static @Nullable String ownerOf(RunPlan plan) {
    return plan.isForUser() ? plan.caller().userId() : null;
  }

  private @Nullable Object preparedAnswer(ToolAsk ask) {
    String answers =
        contentService.load(ask.plan().tenantId(), ask.plan().rehearsal().toolAnswers());
    return SpecJson.readValues(answers).get(ask.tool());
  }

  private static Optional<UUID> idIn(@Nullable Object text) {
    try {
      return Optional.of(UUID.fromString(String.valueOf(text)));
    } catch (IllegalArgumentException notAnId) {
      return Optional.empty();
    }
  }

  private ToolStep done(ToolAsk ask, String text, Object result, boolean isOutsideText) {
    RunPlan plan = ask.plan();
    String name = RunContentService.nameOf(ask.callId());
    ContentRef message = contentService.saveToolMessage(ask, text, isOutsideText);
    recordStepService.record(
        plan.tenantId(),
        new StepRow(
            plan.runId(),
            name,
            StepSummary.StepKind.MEMORY,
            ask.tool(),
            "finished",
            contentService.saveText(plan, name + "-input", SpecJson.write(ask.arguments())),
            message,
            0,
            BigDecimal.ZERO,
            0));
    return new ToolStep(
        ToolOutcome.Status.FINISHED, message, result, null, isOutsideText, null, 0, null);
  }

  private record Entry(UUID memoryId, Memory.Kind kind, String text, boolean isFromOutside) {}
}
