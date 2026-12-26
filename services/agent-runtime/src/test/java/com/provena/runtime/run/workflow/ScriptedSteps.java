package com.provena.runtime.run.workflow;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.completion.Usage;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.approval.model.AskPerson;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.TestAgents;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.TeamCase;
import com.provena.runtime.run.model.TeamPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.RunMode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Stands in for models, tools and people. It does what the test told it, and remembers what it saw.
 */
class ScriptedSteps
    implements RunActivities, ModelActivities, ReadActivities, WriteActivities, SearchActivities {

  final List<ToolAsk> calls = new CopyOnWriteArrayList<>();
  final List<String> refusals = new CopyOnWriteArrayList<>();
  final List<String> instructions = new CopyOnWriteArrayList<>();
  final List<Boolean> reminders = new CopyOnWriteArrayList<>();
  final List<String> prompts = new CopyOnWriteArrayList<>();
  final List<Long> waits = new CopyOnWriteArrayList<>();
  final Set<String> brokenTools = ConcurrentHashMap.newKeySet();
  volatile Map<String, Object> toolResult = Map.of("total", 200);
  final List<String> newsReads = new CopyOnWriteArrayList<>();
  final Queue<String> teamAnswers = new ConcurrentLinkedQueue<>();
  final Queue<ContentRef> news = new ConcurrentLinkedQueue<>();
  final List<ModelAsk> modelAsks = new CopyOnWriteArrayList<>();
  volatile TeamCase teamCase;
  final Queue<ToolOutcome.Status> nextOutcomes = new ConcurrentLinkedQueue<>();
  volatile Function<UUID, PersonDecision> whenAsked;
  volatile Consumer<PersonDecision> tellRun;
  volatile AgentSpec spec = TestAgents.spec(AgentType.TASK, List.of(), null);
  volatile RunResult finished;
  final List<UUID> compared = new CopyOnWriteArrayList<>();
  final List<UUID> measured = new CopyOnWriteArrayList<>();
  volatile int crashes;
  volatile Runnable whilePreparingMember = () -> {};
  volatile int steps = 6;
  private final Queue<ModelStep> script = new ConcurrentLinkedQueue<>();

  void modelSays(ToolRequest... requests) {
    script.add(step(List.of(requests), null));
  }

  /** A model that fills in named fields. Null stands for a model that left some out. */
  void modelFillsIn(Map<String, Object> fields) {
    Usage usage = new Usage(5, 5, new BigDecimal("0.1"), "INR");
    script.add(
        new ModelStep(ref("said"), null, "", List.of(), StopReason.FINISHED, null, usage, fields));
  }

  void modelSaysBadAnswer() {
    script.add(step(List.of(), "no source"));
  }

  private ModelStep step(List<ToolRequest> requests, String problem) {
    Usage usage = new Usage(5, 5, new BigDecimal("0.1"), "INR");
    return new ModelStep(
        ref("said"), ref("answer"), "Words", requests, StopReason.FINISHED, problem, usage, null);
  }

  RunPlan plan() {
    return plan(RunMode.LIVE);
  }

  RunPlan trialPlan() {
    return plan(RunMode.TRIAL);
  }

  private RunPlan plan(RunMode mode) {
    UUID agentId = UUID.randomUUID();
    Caller caller = new Caller(UUID.randomUUID(), "user", "User", Set.of());
    return new RunPlan(
        caller,
        UUID.randomUUID(),
        agentId,
        1,
        mode,
        true,
        ref("input"),
        withSteps(RunBudget.from(spec.limits())),
        null,
        null,
        null,
        null,
        null);
  }

  @Override
  public ModelStep askModel(ModelAsk ask) {
    modelAsks.add(ask);
    prompts.add(String.valueOf(ask.prompt()));
    return script.remove();
  }

  @Override
  public ToolStep readTool(ToolAsk ask) {
    return useTool(ask);
  }

  @Override
  public ToolStep useTool(ToolAsk ask) {
    calls.add(ask);
    if (crashes > 0) {
      crashes--;
      throw new IllegalStateException("The worker crashed");
    }
    ToolOutcome.Status status =
        nextOutcomes.isEmpty() ? ToolOutcome.Status.FINISHED : nextOutcomes.remove();
    if (brokenTools.contains(ask.tool())
        || brokenTools.contains(ask.arguments().getOrDefault("id", ""))) {
      status = ToolOutcome.Status.FAILED;
    }
    ToolOutcome.ActionToApprove action =
        new ToolOutcome.ActionToApprove("print", "manager", Map.of());
    return new ToolStep(status, ref("tool"), toolResult, "why", true, action, 0, null);
  }

  @Override
  public RunResult runCustomAgent(RunPlan plan) {
    throw new UnsupportedOperationException();
  }

  @Override
  public ToolStep useMemory(ToolAsk ask) {
    return useTool(ask);
  }

  @Override
  public ToolStep readSkill(ToolAsk ask) {
    return useTool(ask);
  }

  @Override
  public ToolStep searchKnowledge(ToolAsk ask) {
    return useTool(ask);
  }

  @Override
  public RunSetup prepare(RunPlan plan) {
    AgentSpec own = plan.parent() == null ? spec : TestAgents.spec(AgentType.TASK, List.of(), null);
    return new RunSetup(TestAgents.bundle(plan.agentId(), own), List.of(ref("first")), false);
  }

  @Override
  public Map<String, Object> readInput(RunPlan plan) {
    return Map.of("id", "INV-1");
  }

  @Override
  public ContentRef saveInstruction(RunPlan plan, String stepKey, String text) {
    instructions.add(text);
    return ref("instruction");
  }

  @Override
  public ToolStep saveRefusal(ToolAsk ask, String reason) {
    refusals.add(reason);
    return new ToolStep(
        ToolOutcome.Status.REFUSED, ref("refusal"), null, reason, false, null, 0, null);
  }

  @Override
  public ContentRef saveAnswer(RunPlan plan, String text) {
    return ref(text);
  }

  @Override
  public UUID askPerson(AskPerson question) {
    UUID approvalId = UUID.randomUUID();
    if (whenAsked != null) {
      // The decision may arrive even before the workflow knows the ID of its card.
      tellRun.accept(whenAsked.apply(approvalId));
    }
    return approvalId;
  }

  @Override
  public void remind(RunPlan plan, UUID approvalId, boolean isEscalation) {
    reminders.add(isEscalation);
  }

  @Override
  public PersonDecision expire(RunPlan plan, UUID approvalId) {
    return new PersonDecision(approvalId, ApprovalVerdict.EXPIRED, null, null);
  }

  @Override
  public TeamPlan prepareTeamRun(TeamAsk ask) {
    whilePreparingMember.run();
    RunPlan master = ask.ask().plan();
    RunPlan.Parent parent = new RunPlan.Parent(master.runId(), master.agentId(), 1, 1, teamCase);
    return new TeamPlan(
        new RunPlan(
            master.caller(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            1,
            RunMode.LIVE,
            true,
            ref("task"),
            ask.budget(),
            null,
            null,
            parent,
            null,
            null),
        null);
  }

  @Override
  public ToolStep saveTeamAnswer(ToolAsk ask, RunResult result) {
    return new ToolStep(
        ToolOutcome.Status.FINISHED,
        ref("team"),
        Map.of("text", teamAnswers.isEmpty() ? "The helper is done" : teamAnswers.remove()),
        null,
        true,
        null,
        result.tokens(),
        result.cost());
  }

  @Override
  public void compareWithPeople(RunPlan plan, RunResult result) {
    compared.add(plan.runId());
  }

  @Override
  public void measure(RunPlan plan, RunResult result) {
    measured.add(plan.runId());
  }

  @Override
  public ToolStep tellColleague(ToolAsk ask) {
    return useTool(ask);
  }

  @Override
  public ContentRef readNews(RunPlan plan, String stepKey) {
    newsReads.add(stepKey);
    return news.poll();
  }

  @Override
  public void noteWait(RunPlan plan, String stepKey, long untilMillis) {
    waits.add(untilMillis);
  }

  @Override
  public void finish(RunPlan plan, RunResult result) {
    finished = result;
  }

  @Override
  public void reply(RunPlan plan, RunResult result) {}

  private RunBudget withSteps(RunBudget usual) {
    return new RunBudget(steps, usual.millis(), usual.tokens(), usual.cost(), usual.currency());
  }

  private static ContentRef ref(String key) {
    return new ContentRef(key, 1, false);
  }
}
