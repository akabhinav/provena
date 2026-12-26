package com.provena.models.completion.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.Payer;
import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.spec.ModelTier;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class AnthropicClientTest {

  private final ProviderHttp http = mock(ProviderHttp.class);
  private final AnthropicClient client = new AnthropicClient(http);
  private final ProviderSettings provider =
      new ProviderSettings("anthropic", "https://x", "key", 1, false, null, null);

  @Test
  void aToolRequestKeepsItsDottedName() {
    answerWith(
        """
        {"stop_reason":"tool_use","usage":{"input_tokens":5,"cache_read_input_tokens":7,"output_tokens":3},
         "content":[{"type":"thinking","thinking":""},
                    {"type":"tool_use","id":"t1","name":"orders__get","input":{"id":"A1"}}]}
        """);

    ModelAnswer answer = client.ask(provider, "claude-sonnet-5-6", request());

    assertThat(answer.toolRequests())
        .containsExactly(new ToolRequest("t1", "orders.get", Map.of("id", "A1")));
    assertThat(answer.inputTokens()).isEqualTo(12);
  }

  @Test
  void aCutOffAnswerNeverCarriesAToolRequest() {
    answerWith(
        """
        {"stop_reason":"max_tokens","content":[{"type":"tool_use","id":"t1","name":"orders__get","input":{}}]}
        """);

    ModelAnswer answer = client.ask(provider, "claude-sonnet-5-6", request());

    assertThat(answer.stop()).isEqualTo(StopReason.TOO_LONG);
    assertThat(answer.toolRequests()).isEmpty();
  }

  @Test
  void anAnswerInPiecesBecomesOneAnswer() {
    List<String> events =
        List.of(
            "{'type':'message_start','message':{'usage':{'input_tokens':5,'output_tokens':1}}}",
            "{'type':'content_block_start','index':0,'content_block':{'type':'text','text':''}}",
            "{'type':'content_block_delta','index':0,'delta':{'type':'text_delta','text':'I look.'}}",
            "{'type':'content_block_start','index':1,"
                + "'content_block':{'type':'tool_use','id':'t1','name':'orders__get','input':{}}}",
            "{'type':'content_block_delta','index':1,"
                + "'delta':{'type':'input_json_delta','partial_json':'{\\'id\\':\\'A1\\'}'}}",
            "{'type':'message_delta','delta':{'stop_reason':'tool_use'},'usage':{'output_tokens':9}}",
            "{'type':'message_stop'}");
    doAnswer(
        call -> {
          Consumer<JsonNode> onPiece = call.getArgument(3);
          events.forEach(
              event -> onPiece.accept(SpecJson.MAPPER.readTree(event.replace("'", "\""))));
          return null;
        })
        .when(http)
        .stream(any(), any(), any(), any());
    AnswerListener listener = mock(AnswerListener.class);

    ModelAnswer answer = client.ask(provider, "claude-sonnet-5-6", request(), listener);

    verify(listener).onText("I look.");
    assertThat(answer)
        .isEqualTo(
            new ModelAnswer(
                "I look.",
                List.of(new ToolRequest("t1", "orders.get", Map.of("id", "A1"))),
                StopReason.FINISHED,
                5,
                9));
  }

  private void answerWith(String json) {
    when(http.post(any(), any(), any())).thenReturn(SpecJson.MAPPER.readTree(json));
  }

  private CompletionRequest request() {
    return new CompletionRequest(
        new Payer(null, null, null, null),
        CompletionRequest.Purpose.STUDIO,
        ModelTier.BALANCED,
        null,
        List.of(new ChatMessage(ChatMessage.Role.USER, "hi", null, null)),
        List.of(new ToolOffer("orders.get", "Reads an order", Map.of("type", "object"))),
        null,
        100,
        "USD",
        0);
  }
}
