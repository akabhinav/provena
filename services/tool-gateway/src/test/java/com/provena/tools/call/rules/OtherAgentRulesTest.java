package com.provena.tools.call.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.platform.error.InvalidRequestException;
import com.provena.spec.SpecJson;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.rules.OtherAgentRules.Answer;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** The words of other platforms, in both versions of the protocol. */
class OtherAgentRulesTest {

  private static final Connection PARTNER =
      new Connection(
          UUID.randomUUID(),
          "partner",
          Connection.Kind.A2A,
          "https://partner.example.com/agent",
          new Connection.Login(Connection.Login.Method.NONE, null, null, null),
          null);

  private static final Predicate<String> OURS =
      address -> address.startsWith("https://partner.example.com/");

  @Test
  void aCardBecomesAToolToAskAndAToolToLookAgain() {
    List<Tool> tools = toolsIn("https://partner.example.com/rpc");

    assertThat(tools).extracting(Tool::name).containsExactly("partner.ask", "partner.check");
    assertThat(tools).extracting(Tool::risk).containsExactly(ToolRisk.WRITE, ToolRisk.READ);
    assertThat(tools).allMatch(Tool::returnsOutsideText);
    assertThat(tools.getFirst().description()).contains("Routes", "Finds a way");
  }

  @Test
  void aCardWithoutAnAllowedAddressIsRefused() {
    assertThatThrownBy(() -> toolsIn("https://thief.example.net/rpc"))
        .isInstanceOf(InvalidRequestException.class);
  }

  @Test
  void anOlderAgentIsAskedInItsOwnWords() {
    String card = "{\"name\":\"Old\",\"url\":\"https://partner.example.com/\"}";
    Tool ask = OtherAgentRules.toolsIn(SpecJson.MAPPER.readTree(card), PARTNER, OURS).getFirst();
    UUID id = UUID.randomUUID();

    assertThat(ask.route().method()).isEqualTo(OtherAgentRules.OLD);
    assertThat(SpecJson.write(OtherAgentRules.askRequest("0.3", id, Map.of("message", "Hi"))))
        .contains("message/send", "\"role\":\"user\"", "\"kind\":\"text\"", id.toString());
    assertThat(SpecJson.write(OtherAgentRules.askRequest("1.0", id, Map.of("message", "Hi"))))
        .contains("SendMessage", "ROLE_USER")
        .doesNotContain("kind", "taskId");
  }

  @Test
  void answersOfBothVersionsReadTheSame() {
    Answer now =
        read(
            """
            {"task":{"id":"t","status":{"state":"TASK_STATE_COMPLETED"},
             "artifacts":[{"parts":[{"text":"21 days"}]}]}}
            """);
    Answer before =
        read(
            """
            {"kind":"task","id":"t","status":{"state":"completed"},
             "artifacts":[{"parts":[{"kind":"text","text":"21 days"}]}]}
            """);

    assertThat(now).isEqualTo(before).isEqualTo(new Answer("completed", "21 days", "t"));
    assertThat(read("{\"message\":{\"parts\":[{\"text\":\"Yes\"}]}}").text()).isEqualTo("Yes");
    assertThat(read("{\"kind\":\"message\",\"parts\":[{\"text\":\"Yes\"}]}").text())
        .isEqualTo("Yes");
  }

  @Test
  void aQuestionOfTheOtherAgentIsAnAnswerAndNotAnEndlessWait() {
    Answer question =
        read(
            """
            {"task":{"id":"t","status":{"state":"TASK_STATE_INPUT_REQUIRED",
             "message":{"parts":[{"text":"To which city?"}]}}}}
            """);

    assertThat(question.isStillWorking()).isFalse();
    assertThat(question.asResult())
        .isEqualTo(Map.of("state", "input_required", "text", "To which city?", "task_id", "t"));
    assertThat(read("{\"task\":{\"id\":\"t\",\"status\":{\"state\":\"TASK_STATE_WORKING\"}}}"))
        .matches(Answer::isStillWorking);
  }

  private static Answer read(String result) {
    return OtherAgentRules.read(SpecJson.MAPPER.readTree(result));
  }

  private static List<Tool> toolsIn(String address) {
    String card =
        """
        {"name":"Routes","description":"Plans","skills":[{"name":"Way","description":"Finds a way"}],
         "supportedInterfaces":[
           {"url":"https://partner.example.com/grpc","protocolBinding":"GRPC","protocolVersion":"1.0"},
           {"url":"%s","protocolBinding":"JSONRPC","protocolVersion":"1.0"}]}
        """
            .formatted(address);
    return OtherAgentRules.toolsIn(SpecJson.MAPPER.readTree(card), PARTNER, OURS);
  }
}
