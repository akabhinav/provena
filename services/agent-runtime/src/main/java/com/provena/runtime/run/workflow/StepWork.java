package com.provena.runtime.run.workflow;

import com.provena.contract.completion.StopReason;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunProgress;
import com.provena.runtime.run.rules.FixedStepRules;
import com.provena.runtime.run.rules.VoteRules;
import com.provena.runtime.run.workflow.StepCalls.Done;
import com.provena.runtime.run.workflow.StepCalls.Filled;
import com.provena.runtime.run.workflow.StepCalls.Results;
import com.provena.spec.FixedStep;
import com.provena.spec.StepCall;
import io.temporal.failure.ActivityFailure;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Does the work of one step of a fixed workflow, and says what it gave. */
final class StepWork {

  private final ModelActivities models = Activities.models();
  private final RunActivities records = Activities.records();
  private final RunPlan plan;
  private final ToolDesk toolDesk;
  private final StepCalls calls;

  StepWork(RunPlan plan, ToolDesk toolDesk, StepCalls calls) {
    this.plan = plan;
    this.toolDesk = toolDesk;
    this.calls = calls;
  }

  Outcome carryOut(FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    return switch (step.kind()) {
      case TOOL, AGENT -> doOne(step, number, known, before);
      case TOGETHER -> doTogether(step, number, known, before);
      case EACH -> doForEach(step, number, known, before);
      case MODEL -> askModel(step, number, known, before);
      case WAIT -> waitForTime(step, number, known, before);
      case VOTE -> takeVote(step, number, known, before);
      case REPEAT, DECISION, END -> new Outcome(null, null, before);
    };
  }

  private Outcome doOne(FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    String callId = callId(number, step.id());
    Results results = calls.carryOut(List.of(new Filled(callId, step.ownCall(), known)), before);
    String problem = results.firstProblem();
    Object result = problem == null ? results.done().getFirst().result() : Map.of("error", problem);
    return new Outcome(result, problem, results.progress());
  }

  private Outcome doTogether(
      FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    List<Filled> filled =
        step.calls().stream()
            .map(call -> new Filled(callId(number, step.id() + ":" + call.name()), call, known))
            .toList();
    Results results = calls.carryOut(filled, before);
    Map<String, Object> byName = new LinkedHashMap<>();
    List<String> problems = new ArrayList<>();
    for (int index = 0; index < filled.size(); index++) {
      StepCall call = step.calls().get(index);
      Done done = results.done().get(index);
      if (done.problem() == null) {
        byName.put(call.name(), done.result());
      } else {
        byName.put(call.name(), Map.of("error", done.problem()));
        problems.add(call.name() + ": " + done.problem());
      }
    }
    return withProblems(byName, problems, results.progress());
  }

  /** Every agent answers on its own. An agent that fails gives no vote, and the others count. */
  private Outcome takeVote(
      FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    List<Filled> filled =
        step.calls().stream()
            .map(call -> {
              String callId = callId(number, step.id() + ":" + call.name());
              return new Filled(callId, VoteRules.questionFor(step, call), known);
            })
            .toList();
    Results results = calls.carryOut(filled, before);
    Map<String, String> answers = new LinkedHashMap<>();
    for (int index = 0; index < filled.size(); index++) {
      Done done = results.done().get(index);
      if (done.problem() == null && done.result() instanceof Map<?, ?> said) {
        answers.put(filled.get(index).call().name(), String.valueOf(said.get("text")));
      }
    }
    return answers.isEmpty()
        ? failed("Nobody could vote: " + results.firstProblem(), results.progress())
        : new Outcome(VoteRules.count(step, answers), null, results.progress());
  }

  private Outcome doForEach(
      FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    List<?> items = FixedStepRules.itemsOf(step, known);
    List<Filled> filled = new ArrayList<>();
    for (int index = 0; index < items.size(); index++) {
      Map<String, Object> withItem = new HashMap<>(known);
      withItem.put("item", items.get(index));
      String callId = callId(number, step.id() + ":" + (index + 1));
      filled.add(new Filled(callId, step.ownCall(), withItem));
    }
    Results results = calls.carryOut(filled, before);
    List<Object> good = new ArrayList<>();
    List<String> problems = new ArrayList<>();
    for (int index = 0; index < items.size(); index++) {
      Done done = results.done().get(index);
      if (done.problem() == null) {
        good.add(done.result() == null ? Map.of() : done.result());
      } else {
        problems.add("Item " + (index + 1) + ": " + done.problem());
      }
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("results", good);
    result.put("done", good.size());
    result.put("failed", problems.size());
    return withProblems(result, problems, results.progress());
  }

  private Outcome askModel(
      FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    String prompt = FixedStepRules.fillPrompt(step.prompt(), known, before.hasReadOutsideText());
    ModelStep said;
    try {
      ModelAsk ask = new ModelAsk(plan, before, number + "-" + step.id(), prompt, step.fields());
      said = models.askModel(ask);
    } catch (ActivityFailure failure) {
      return failed(FailureText.explain(failure), before);
    }
    RunProgress after = before.afterModel(said);
    if (said.stop() == StopReason.DECLINED) {
      return failed("The model gave no answer", after);
    }
    if (!step.fields().isEmpty()) {
      return said.fields() == null
          ? failed("The model did not fill in all fields", after)
          : new Outcome(said.fields(), null, after);
    }
    return said.answer() == null
        ? failed("The model gave no answer", after)
        : new Outcome(Map.of("text", said.text()), null, after);
  }

  /** The time does not count for the limit, and a test or a trial does not wait at all. */
  private Outcome waitForTime(
      FixedStep step, int number, Map<String, Object> known, RunProgress before) {
    long minutes = FixedStepRules.minutesOf(step, known);
    long started = Workflow.currentTimeMillis();
    Duration time = Duration.ofMinutes(minutes);
    records.noteWait(plan, number + "-" + step.id(), started + time.toMillis());
    if (!plan.isPractice()) {
      Workflow.await(time, () -> toolDesk.stopReason() != null);
    }
    long waited = Workflow.currentTimeMillis() - started;
    return new Outcome(Map.of("minutes", minutes), null, before.afterWaiting(waited));
  }

  private Outcome withProblems(
      Map<String, Object> result, List<String> problems, RunProgress progress) {
    if (problems.isEmpty()) {
      return new Outcome(result, null, progress);
    }
    String all = String.join("; ", problems);
    result.put("error", all);
    return new Outcome(result, all, progress);
  }

  private Outcome failed(String problem, RunProgress progress) {
    return new Outcome(Map.of("error", problem), problem, progress);
  }

  private String callId(int number, String name) {
    return plan.runId() + ":" + number + ":" + name;
  }

  /** What the step gave to later steps, and what went wrong. */
  record Outcome(@Nullable Object result, @Nullable String problem, RunProgress progress) {}
}
