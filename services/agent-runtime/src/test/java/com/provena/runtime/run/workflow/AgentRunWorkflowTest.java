package com.provena.runtime.run.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.secret.SecretBox;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.TestAgents;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.temporal.TemporalConfig;
import com.provena.spec.AgentType;
import com.provena.spec.FixedStep;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.client.WorkflowOptions;
import io.temporal.testing.TestEnvironmentOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Runs real workflows on Temporal's test server. Its clock jumps ahead, so days pass in a moment.
 */
@Timeout(30)
class AgentRunWorkflowTest {

  private static final SecretBox BOX =
      new SecretBox("MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=");

  private final ScriptedSteps steps = new ScriptedSteps();
  private TestWorkflowEnvironment temporal;

  @BeforeEach
  void setUp() {
    WorkflowClientOptions client =
        WorkflowClientOptions.newBuilder()
            .setDataConverter(TemporalConfig.dataConverter(BOX))
            .build();
    temporal =
        TestWorkflowEnvironment.newInstance(
            TestEnvironmentOptions.newBuilder().setWorkflowClientOptions(client).build());
    for (String queue :
        List.of(Queues.RUNS, Queues.MODELS, Queues.READS, Queues.WRITES, Queues.SEARCH)) {
      Worker worker = temporal.newWorker(queue);
      worker.registerActivitiesImplementations(steps);
      if (Queues.RUNS.equals(queue)) {
        worker.registerWorkflowImplementationTypes(AgentRunWorkflowImpl.class);
      }
    }
    temporal.start();
  }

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
    AgentRunWorkflow workflow = workflow(plan);
    temporal.registerDelayedCallback(Duration.ofHours(1), () -> workflow.stop("Paused"));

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

  @Test
  void aFixedWorkflowFollowsItsStepsWithoutAModel() {
    FixedStep read =
        new FixedStep(
            "read",
            FixedStep.Kind.TOOL,
            null,
            "invoices.get",
            Map.of("id", "{{input.id}}"),
            null,
            null,
            null,
            "check",
            null);
    FixedStep check =
        new FixedStep(
            "check",
            FixedStep.Kind.DECISION,
            null,
            null,
            null,
            null,
            new FixedStep.Condition("{{steps.read.total}}", FixedStep.Comparison.MORE_THAN, 100),
            null,
            "big",
            "small");
    FixedStep big =
        new FixedStep(
            "big",
            FixedStep.Kind.END,
            null,
            null,
            null,
            null,
            null,
            "Big: {{steps.read.total}}",
            null,
            null);
    FixedStep small =
        new FixedStep(
            "small", FixedStep.Kind.END, null, null, null, null, null, "Small", null, null);
    steps.spec = TestAgents.spec(AgentType.WORKFLOW, List.of(read, check, big, small), null);

    RunResult result = run(steps.plan());

    assertThat(result.status()).isEqualTo(RunStatus.FINISHED);
    assertThat(steps.calls.getFirst().arguments()).containsEntry("id", "INV-1");
    assertThat(result.answer().key()).isEqualTo("Big: 200");
  }

  private static ToolRequest tool(String name) {
    return new ToolRequest("request", name, Map.of("agent", "helper", "amount", 10));
  }

  private RunResult run(RunPlan plan) {
    return workflow(plan).run(plan);
  }

  private AgentRunWorkflow workflow(RunPlan plan) {
    WorkflowOptions options =
        WorkflowOptions.newBuilder()
            .setTaskQueue(Queues.RUNS)
            .setWorkflowId(plan.runId().toString())
            .build();
    AgentRunWorkflow workflow =
        temporal.getWorkflowClient().newWorkflowStub(AgentRunWorkflow.class, options);
    steps.tellRun =
        decision ->
            temporal
                .getWorkflowClient()
                .newWorkflowStub(AgentRunWorkflow.class, plan.runId().toString())
                .decide(decision);
    return workflow;
  }
}
