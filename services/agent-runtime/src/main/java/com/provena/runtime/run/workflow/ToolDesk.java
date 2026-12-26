package com.provena.runtime.run.workflow;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.completion.ToolRequest;
import com.provena.runtime.approval.model.AskPerson;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunProgress;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.rules.LimitRules;
import com.provena.runtime.run.rules.TeamRules;
import com.provena.runtime.run.rules.ToolRoutes;
import com.provena.runtime.run.rules.ToolRoutes.Route;
import com.provena.spec.ActionFingerprint;
import com.provena.spec.AgentBundle;
import io.temporal.workflow.Async;
import io.temporal.workflow.Promise;
import io.temporal.workflow.Workflow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Carries out the tool calls that a model asked for. Reads run together, writes one by one. */
final class ToolDesk {

  private static final int MOST_ROUNDS = 5;

  private final RunPlan plan;
  private final AgentBundle bundle;
  private final PersonDesk personDesk;
  private final TeamDesk teamDesk;
  private final RunActivities records = Activities.records();
  private final ReadActivities reads = Activities.reads();
  private final ReadActivities slowReads = Activities.slowReads();
  private final WriteActivities writes = Activities.writes();
  private final WriteActivities slowWrites = Activities.slowWrites();
  private final SearchActivities search = Activities.search();

  ToolDesk(RunPlan plan, AgentBundle bundle, PersonDesk personDesk, TeamDesk teamDesk) {
    this.plan = plan;
    this.bundle = bundle;
    this.personDesk = personDesk;
    this.teamDesk = teamDesk;
  }

  @Nullable String stopReason() {
    return personDesk.stopReason();
  }

  long waitedMillis() {
    return personDesk.waitedMillis();
  }

  RunProgress handleAll(List<ToolRequest> requests, String stepKey, RunProgress before) {
    long waitedBefore = personDesk.waitedMillis();
    long started = Workflow.currentTimeMillis();
    List<ToolAsk> asks = new ArrayList<>();
    RunProgress progress = before;
    for (int index = 0; index < requests.size(); index++) {
      ToolRequest request = requests.get(index);
      String callId = plan.runId() + ":" + stepKey + ":" + (index + 1);
      asks.add(ask(callId, request, before.hasReadOutsideText()));
      progress = progress.countCall(ActionFingerprint.of(request.name(), request.arguments()));
    }
    for (ToolStep step : carryOut(asks, before)) {
      progress = progress.afterTool(step);
    }
    // Team members have their own time limits, so their time does not count for the master.
    boolean hasTeamWork = asks.stream().anyMatch(ask -> routeOf(ask) == Route.TEAM);
    return progress.afterWaiting(
        hasTeamWork
            ? Workflow.currentTimeMillis() - started
            : personDesk.waitedMillis() - waitedBefore);
  }

  /** Does one action and stays with it until it has happened, or until a person said no. */
  ToolStep carryOutOne(ToolAsk first) {
    ToolAsk ask = first;
    for (int round = 1; round <= MOST_ROUNDS; round++) {
      ToolStep step = send(ask);
      if (!step.needsPerson()) {
        return step;
      }
      if (plan.isTest()) {
        if (ask.isRehearsedApproval() || !plan.rehearsal().isApproved()) {
          return step;
        }
        ask = ask.approvedInRehearsal();
        continue;
      }
      PersonDecision decision = personDesk.ask(new AskPerson(plan, ask, step));
      if (decision.verdict() == ApprovalVerdict.REJECTED
          || decision.verdict() == ApprovalVerdict.EXPIRED) {
        return records.saveRefusal(ask, PersonDesk.explain(decision));
      }
      ask =
          decision.verdict() == ApprovalVerdict.EDITED
              ? ask.withArguments(decision.editedArguments(), round)
              : ask.withApproval(decision.approvalId());
    }
    return records.saveRefusal(ask, "The facts kept changing, so this was not done");
  }

  ToolAsk ask(String callId, ToolRequest request, boolean hasReadOutsideText) {
    return new ToolAsk(
        plan,
        callId,
        request.id(),
        request.name(),
        request.arguments(),
        hasReadOutsideText,
        null,
        false);
  }

  private List<ToolStep> carryOut(List<ToolAsk> asks, RunProgress progress) {
    int teamParts = (int) asks.stream().filter(ask -> routeOf(ask) == Route.TEAM).count();
    Map<ToolAsk, Promise<ToolStep>> together = new LinkedHashMap<>();
    int partsStarted = 0;
    for (ToolAsk ask : asks) {
      if (routeOf(ask) == Route.TEAM && partsStarted++ < TeamRules.MOST_PARTS) {
        RunBudget share =
            LimitRules.share(progress, plan.budget(), Math.min(teamParts, TeamRules.MOST_PARTS));
        together.put(ask, Async.function(teamDesk::delegate, new TeamAsk(ask, share)));
      } else if (routeOf(ask) != Route.WRITE && routeOf(ask) != Route.TEAM) {
        together.put(ask, Async.function(this::carryOutOne, ask));
      }
    }
    List<ToolStep> steps = new ArrayList<>();
    for (ToolAsk ask : asks) {
      steps.add(together.containsKey(ask) ? together.get(ask).get() : carryOutAlone(ask));
    }
    return steps;
  }

  private ToolStep carryOutAlone(ToolAsk ask) {
    if (routeOf(ask) == Route.TEAM) {
      return records.saveRefusal(
          ask, "Hand work or questions to at most " + TeamRules.MOST_PARTS + " agents at once");
    }
    return stopReason() == null
        ? carryOutOne(ask)
        : records.saveRefusal(ask, "The run was stopped");
  }

  private ToolStep send(ToolAsk ask) {
    return switch (routeOf(ask)) {
      case MEMORY -> records.useMemory(ask);
      case SKILL -> records.readSkill(ask);
      case NOTE -> records.tellColleague(ask);
      case SEARCH -> search.searchKnowledge(ask);
      case READ, TEAM -> reads.readTool(ask);
      case SLOW_READ -> slowReads.readTool(ask);
      case WRITE ->
          ToolRoutes.isSandboxTool(ask.tool()) ? slowWrites.useTool(ask) : writes.useTool(ask);
    };
  }

  private Route routeOf(ToolAsk ask) {
    return ToolRoutes.routeOf(ask.tool(), bundle);
  }
}
