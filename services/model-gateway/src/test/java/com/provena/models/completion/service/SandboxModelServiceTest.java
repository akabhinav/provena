package com.provena.models.completion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.RunUsage;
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

  private static final SandboxRun RUN =
      new SandboxRun(
          UUID.randomUUID(),
          UUID.randomUUID(),
          1,
          RunMode.LIVE,
          1000,
          BigDecimal.TEN,
          "INR",
          null,
          null);

  private final ModelCallService fresh = mock(ModelCallService.class);
  private final ReadUsageService usage = mock(ReadUsageService.class);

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

  @Test
  void aRunThatHasSpentItsMoneyGetsNoMoreAnswers() {
    assertThatThrownBy(() -> ask("{}", "10.00"))
        .isInstanceOf(BudgetUsedUpException.class)
        .hasMessageContaining("cost limit of 10 INR");
    verify(fresh, never()).complete(any(), any());
  }

  private void ask(String body, String spent) {
    when(usage.ofRun(any(), any())).thenReturn(new RunUsage(5, new BigDecimal(spent)));
    new SandboxModelService(fresh, usage)
        .complete(UUID.randomUUID(), RUN, SpecJson.MAPPER.readTree(body));
  }

  private CompletionRequest requestFor(String body) {
    CompletionResponse answer = mock(CompletionResponse.class);
    when(answer.text()).thenReturn("Hello");
    when(answer.model()).thenReturn("model");
    when(answer.toolRequests()).thenReturn(List.of());
    when(answer.usage()).thenReturn(new Usage(1, 1, BigDecimal.ONE, "INR"));
    when(fresh.complete(any(), any())).thenReturn(answer);
    ask(body, "9.99");
    ArgumentCaptor<CompletionRequest> sent = ArgumentCaptor.forClass(CompletionRequest.class);
    verify(fresh, atLeastOnce()).complete(any(), sent.capture());
    return sent.getValue();
  }
}
