package com.provena.runtime.run.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.TestAgents;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.TeamCase;
import com.provena.runtime.run.model.TeamMessage;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.spec.AgentType;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Runs real workflows on Temporal's test server. Its clock jumps ahead, so days pass in a moment.
 */
@Timeout(30)
class AgentRunWorkflowTest {

  private final ScriptedSteps steps = new ScriptedSteps();
  private final TemporalForTests temporal = new TemporalForTests(steps);

  @AfterEach
  void tearDown() {
    temporal.close();
  }

  @Test
  void anAgentReadsPaysAndAnswers() {
    steps.modelSays(tool("invoices.get"));
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();

    RunResult result = run(steps.plan());

    assertThat(result.status()).isEqualTo(RunStatus.FINISHED);
    assertThat(steps.calls)
        .extracting(ToolAsk::tool)
        .containsExactly("invoices.get", "payments.schedule");
    assertThat(result.tokens()).isEqualTo(30);
    assertThat(steps.finished).isEqualTo(result);
  }

  @Test
  void anApprovedActionIsSentAgainWithTheSameCallId() {
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_APPROVAL);
    steps.whenAsked =
        decision -> new PersonDecision(decision, ApprovalVerdict.APPROVED, null, null);

    assertThat(run(steps.plan()).status()).isEqualTo(RunStatus.FINISHED);

    assertThat(steps.calls).hasSize(2);
    assertThat(steps.calls.get(1).callId()).isEqualTo(steps.calls.get(0).callId());
    assertThat(steps.calls.get(1).approvalId()).isNotNull();
  }

  @Test
  void anEditedActionIsCheckedFromTheStartUnderANewCallId() {
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_APPROVAL);
    steps.whenAsked =
        decision -> new PersonDecision(decision, ApprovalVerdict.EDITED, Map.of("amount", 5), null);

    run(steps.plan());

    ToolAsk second = steps.calls.get(1);
    assertThat(second.callId()).isNotEqualTo(steps.calls.get(0).callId());
    assertThat(second.approvalId()).isNull();
    assertThat(second.arguments()).containsEntry("amount", 5);
  }

  @Test
  void aRejectedActionIsNeverSentAndTheAgentHearsWhy() {
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_APPROVAL);
    steps.whenAsked =
        decision -> new PersonDecision(decision, ApprovalVerdict.REJECTED, null, "Wrong supplier");

    assertThat(run(steps.plan()).status()).isEqualTo(RunStatus.FINISHED);

    assertThat(steps.calls).hasSize(1);
    assertThat(steps.refusals.getFirst()).contains("Wrong supplier");
  }

  @Test
  void anActionWithUnknownResultWaitsForAPersonToCheck() {
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_CHECK);
    steps.whenAsked =
        decision -> new PersonDecision(decision, ApprovalVerdict.HAPPENED, null, null);

    assertThat(run(steps.plan()).status()).isEqualTo(RunStatus.FINISHED);
    assertThat(steps.calls.get(1).approvalId()).isNotNull();
    assertThat(steps.calls.get(1).callId()).isEqualTo(steps.calls.get(0).callId());
  }

  @Test
  void nobodyAnswersSoPeopleAreRemindedAndNothingIsPaid() {
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_APPROVAL);

    RunResult result = run(steps.plan());

    assertThat(result.status())
        .as("waiting did not use up its ten minutes")
        .isEqualTo(RunStatus.FINISHED);
    assertThat(steps.reminders).containsExactly(false, true);
    assertThat(steps.calls).hasSize(1);
    assertThat(steps.refusals.getFirst()).contains("Nobody decided");
  }

  @Test
  void anAgentThatRepeatsItselfIsStopped() {
    for (int time = 0; time < 5; time++) {
      steps.modelSays(tool("invoices.get"));
    }
    RunResult result = run(steps.plan());
    assertThat(result.status()).isEqualTo(RunStatus.STOPPED);
    assertThat(result.reason()).contains("same action three times");
  }

  @Test
  void aBadAnswerGetsOneRepairAndThenFails() {
    steps.modelSaysBadAnswer();
    steps.modelSaysBadAnswer();
    RunResult result = run(steps.plan());
    assertThat(result.status()).isEqualTo(RunStatus.FAILED);
    assertThat(steps.instructions).containsExactly("no source");
  }

  @Test
  void aStoppedRunStopsWhileItWaits() {
    steps.modelSays(tool("payments.schedule"));
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_APPROVAL);
    RunPlan plan = steps.plan();
    AgentRunWorkflow workflow = temporal.start(plan);
    temporal.later(Duration.ofHours(1), () -> workflow.stop("Paused"));

    RunResult result = workflow.run(plan);

    assertThat(result.status()).isEqualTo(RunStatus.STOPPED);
    assertThat(result.reason()).isEqualTo("Paused");
  }

  @Test
  void aCrashingStepIsTriedAgainAndTheRunGoesOn() {
    steps.crashes = 2;
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    assertThat(run(steps.plan()).status()).isEqualTo(RunStatus.FINISHED);
    assertThat(steps.calls)
        .extracting(ToolAsk::callId)
        .hasSize(3)
        .containsOnly(steps.calls.getFirst().callId());
  }

  @Test
  void aMasterHandsWorkToAMemberAndPaysForIt() {
    steps.spec = TestAgents.spec(AgentType.TEAM, List.of(), null);
    steps.modelSays(tool("team.delegate"));
    steps.modelSays();
    steps.modelSays();

    RunResult result = run(steps.plan());

    assertThat(result.status()).isEqualTo(RunStatus.FINISHED);
    assertThat(result.tokens()).as("the member's tokens count too").isEqualTo(30);
  }

  /** Nobody told this member to stop, so it worked on, and the lead waited for it. */
  @Test
  void aStopReachesAMemberThatIsJustAboutToStart() {
    steps.spec = TestAgents.spec(AgentType.TEAM, List.of(), null);
    steps.modelSays(tool("team.delegate"));
    steps.modelSays(tool("payments.schedule"));
    steps.nextOutcomes.add(ToolOutcome.Status.NEEDS_APPROVAL);
    steps.modelSays();
    RunPlan plan = steps.plan();
    AgentRunWorkflow workflow = temporal.start(plan);
    steps.whilePreparingMember = () -> workflow.stop("Paused");

    RunResult result = workflow.run(plan);

    assertThat(result.status()).isEqualTo(RunStatus.STOPPED);
    assertThat(steps.modelAsks).as("one step each at most").hasSizeLessThanOrEqualTo(2);
    assertThat(steps.reminders).as("nobody waits for a person any more").isEmpty();
  }

  @Test
  void aTrialIsComparedWithPeopleAndARealRunIsMeasured() {
    steps.modelSays();
    steps.modelSays();
    RunPlan real = steps.plan();
    run(real);
    RunPlan trial = steps.trialPlan();
    run(trial);

    assertThat(steps.compared).containsExactly(trial.runId());
    assertThat(steps.measured).containsExactly(real.runId());
  }

  @Test
  void anAgentInACaseReadsItsNotesBeforeEachStep() {
    steps.spec = TestAgents.spec(AgentType.TEAM, List.of(), null);
    steps.teamCase = new TeamCase(UUID.randomUUID(), TeamMessage.Kind.TASK, "payer", List.of());
    steps.news.add(new ContentRef("a note", 1, false));
    steps.modelSays(tool("team.delegate"));
    steps.modelSays(tool("team.ask"));
    steps.modelSays();
    steps.modelSays();
    steps.modelSays();

    RunResult result = run(steps.plan());

    assertThat(result.status()).isEqualTo(RunStatus.FINISHED);
    assertThat(result.tokens()).as("lead 2, member 2, colleague 1").isEqualTo(50);
    assertThat(steps.newsReads).as("the lead is in no case itself").hasSize(3);
    ModelAsk afterNote = steps.modelAsks.get(1);
    assertThat(afterNote.progress().messages())
        .extracting(ContentRef::key)
        .containsExactly("first", "a note");
    assertThat(afterNote.progress().hasReadOutsideText()).isTrue();
  }

  @Test
  void aFixedWorkflowFollowsItsStepsWithoutAModel() {
    steps.spec =
        TestAgents.workflow(
            """
            [{"id":"read","kind":"tool","tool":"invoices.get","arguments":{"id":"{{input.id}}"},"next":"check"},
             {"id":"check","kind":"decision","when":{"left":"{{steps.read.total}}","is":"more_than","right":100},
              "next":"big","otherwise":"small"},
             {"id":"big","kind":"end","answer":"Big: {{steps.read.total}}"},
             {"id":"small","kind":"end","answer":"Small"}]
            """);

    RunResult result = run(steps.plan());

    assertThat(result.status()).isEqualTo(RunStatus.FINISHED);
    assertThat(steps.calls.getFirst().arguments()).containsEntry("id", "INV-1");
    assertThat(result.answer().key()).isEqualTo("Big: 200");
  }

  private static ToolRequest tool(String name) {
    return new ToolRequest("request", name, Map.of("agent", "helper", "amount", 10));
  }

  private RunResult run(RunPlan plan) {
    return temporal.start(plan).run(plan);
  }
}
