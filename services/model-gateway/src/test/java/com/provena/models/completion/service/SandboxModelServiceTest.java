package com.provena.models.completion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Usage;
import com.provena.models.completion.model.BudgetLine;
import com.provena.models.completion.model.ModelSettings.TokenLimits;
import com.provena.models.completion.rules.BudgetRules;
import com.provena.platform.security.SandboxRun;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Code in a sandbox writes its own requests, so it may not bend its budget with them. */
class SandboxModelServiceTest {

  @Test
  void aStrangeOutputLengthIsBroughtBackIntoRange() {
    assertThat(requestFor("{\"max_completion_tokens\":-1000000}").maxOutputTokens()).isEqualTo(1);
    assertThat(requestFor("{\"max_completion_tokens\":2000000000}").maxOutputTokens())
        .isEqualTo(32_000);
  }

  @Test
  void theBudgetOfItsRunDoesNotStartAgainAfterTwoMinutes() {
    BudgetLine line =
        BudgetRules.linesFor(
                UUID.randomUUID(),
                requestFor("{}").payer(),
                new TokenLimits(1, 1, 1),
                Instant.now())
            .getFirst();

    assertThat(line.kind()).isEqualTo(BudgetLine.Kind.RUN);
    assertThat(line.lifetimeSeconds()).isGreaterThan(900);
  }

  private CompletionRequest requestFor(String body) {
    CompletionResponse answer = mock(CompletionResponse.class);
    when(answer.text()).thenReturn("Hello");
    when(answer.model()).thenReturn("model");
    when(answer.toolRequests()).thenReturn(List.of());
    when(answer.usage()).thenReturn(new Usage(1, 1, BigDecimal.ONE, "INR"));
    ModelCallService fresh = mock(ModelCallService.class);
    when(fresh.complete(any(), any())).thenReturn(answer);
    SandboxRun run =
        new SandboxRun(
            UUID.randomUUID(), UUID.randomUUID(), 1, RunMode.LIVE, 1000, "INR", null, null);
    new SandboxModelService(fresh).complete(UUID.randomUUID(), run, SpecJson.MAPPER.readTree(body));
    ArgumentCaptor<CompletionRequest> sent = ArgumentCaptor.forClass(CompletionRequest.class);
    verify(fresh).complete(any(), sent.capture());
    return sent.getValue();
  }
}
