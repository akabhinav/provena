package com.provena.runtime.run.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.provena.contract.completion.RunUsage;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.InternalTokens;
import com.provena.platform.security.SandboxRun;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.client.ModelGatewayClient;
import com.provena.runtime.run.client.SandboxClient;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.spec.AgentBundle;
import com.provena.spec.RunMode;
import com.provena.spec.SandboxNeeds;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

/** A program of a customer asks for models itself, and its run must still show what that cost. */
class CustomAgentServiceTest {

  private static final Caller CALLER = new Caller(UUID.randomUUID(), "user", "User", Set.of());
  private static final ContentRef TEXT = new ContentRef("text", 1, false);
  private static final BigDecimal COST = new BigDecimal("0.25");
  private static final RunPlan PLAN =
      new RunPlan(
          CALLER,
          UUID.randomUUID(),
          UUID.randomUUID(),
          1,
          RunMode.LIVE,
          true,
          TEXT,
          new RunBudget(5, 60_000, 1_000, BigDecimal.TEN, "INR"),
          null,
          null,
          null,
          null,
          null);

  private final FindAgentService agents = mock(FindAgentService.class);
  private final RunContentService content = mock(RunContentService.class);
  private final RecordStepService steps = mock(RecordStepService.class);
  private final SandboxClient sandboxes = mock(SandboxClient.class);
  private final ModelGatewayClient models = mock(ModelGatewayClient.class);
  private final InternalTokens tokens = mock(InternalTokens.class);
  private final CustomAgentService service =
      new CustomAgentService(agents, content, steps, sandboxes, models, tokens);

  @BeforeEach
  void prepare() {
    AgentBundle bundle = mock(AgentBundle.class, RETURNS_DEEP_STUBS);
    when(bundle.spec().sandbox()).thenReturn(new SandboxNeeds("image", List.of(), 10, 64));
    when(agents.bundleOf(PLAN)).thenReturn(bundle);
    when(content.load(any(), any())).thenReturn("input");
    when(content.saveText(any(), any(), any())).thenReturn(TEXT);
  }

  @Test
  void theRunAndItsStepShowWhatTheProgramUsed() {
    sandboxAnswers(0);
    when(models.usageOf(CALLER, PLAN.runId())).thenReturn(new RunUsage(120, COST));

    RunResult result = service.run(PLAN);

    ArgumentCaptor<StepRow> step = ArgumentCaptor.forClass(StepRow.class);
    verify(steps).record(eq(CALLER.tenantId()), step.capture());
    assertThat(result.tokens()).isEqualTo(120);
    assertThat(result.cost()).isEqualTo(COST);
    assertThat(step.getValue().tokens()).isEqualTo(120);
    assertThat(step.getValue().cost()).isEqualTo(COST);
  }

  @Test
  void theProgramCarriesTheMoneyLimitOfItsRun() {
    sandboxAnswers(0);
    when(models.usageOf(any(), any())).thenReturn(RunUsage.NOTHING);

    service.run(PLAN);

    ArgumentCaptor<SandboxRun> rights = ArgumentCaptor.forClass(SandboxRun.class);
    verify(tokens).issueForSandbox(any(), rights.capture(), any());
    assertThat(rights.getValue().costLeft()).isEqualTo(BigDecimal.TEN);
  }

  @Test
  void aFailedProgramStillCosts() {
    sandboxAnswers(1);
    when(models.usageOf(CALLER, PLAN.runId())).thenReturn(new RunUsage(120, COST));

    RunResult result = service.run(PLAN);

    assertThat(result.status()).isEqualTo(RunStatus.FAILED);
    assertThat(result.cost()).isEqualTo(COST);
  }

  @Test
  void finishedWorkIsKeptWhenTheUsageCannotBeRead() {
    sandboxAnswers(0);
    when(models.usageOf(CALLER, PLAN.runId()))
        .thenThrow(new RemoteCallException(HttpStatus.GATEWAY_TIMEOUT, "unreachable", "Late", 0));

    assertThat(service.run(PLAN).status()).isEqualTo(RunStatus.FINISHED);
  }

  private void sandboxAnswers(int exitCode) {
    when(sandboxes.run(any(), any()))
        .thenReturn(new SandboxResult(true, "Done", "", exitCode, "stopped"));
  }
}
