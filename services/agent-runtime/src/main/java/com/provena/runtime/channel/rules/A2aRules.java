package com.provena.runtime.channel.rules;

import com.provena.runtime.run.model.RunStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Writes what agents of other platforms read, in version 1.0 of the Agent2Agent protocol. */
public final class A2aRules {

  public static final String VERSION = "1.0";
  public static final int NO_SUCH_METHOD = -32601;
  public static final int BAD_PARAMS = -32602;
  public static final int NO_SUCH_TASK = -32001;
  public static final int CANNOT_CANCEL = -32002;
  public static final int NOT_SUPPORTED = -32004;
  public static final int NO_SUCH_VERSION = -32009;

  private static final List<String> TEXT = List.of("text/plain");

  private A2aRules() {}

  /** What strangers may know about the agent. Its task and its tools stay a secret. */
  public static Map<String, Object> card(String name, String description, String address) {
    Map<String, Object> card = new LinkedHashMap<>();
    card.put("name", name);
    card.put("description", description);
    card.put("version", "1");
    card.put(
        "supportedInterfaces",
        List.of(Map.of("url", address, "protocolBinding", "JSONRPC", "protocolVersion", VERSION)));
    card.put("capabilities", Map.of("streaming", false, "pushNotifications", false));
    card.put(
        "securitySchemes",
        Map.of("secret", Map.of("httpAuthSecurityScheme", Map.of("scheme", "Bearer"))));
    card.put(
        "securityRequirements",
        List.of(Map.of("schemes", Map.of("secret", Map.of("list", List.of())))));
    card.put("defaultInputModes", TEXT);
    card.put("defaultOutputModes", TEXT);
    card.put(
        "skills",
        List.of(
            Map.of(
                "id", "work", "name", name, "description", description, "tags", List.of("agent"))));
    return card;
  }

  public static Map<String, Object> task(
      UUID runId, UUID contextId, RunStatus status, @Nullable String text) {
    Map<String, Object> state = new LinkedHashMap<>();
    state.put("state", stateOf(status));
    Map<String, Object> task = new LinkedHashMap<>();
    task.put("id", runId.toString());
    task.put("contextId", contextId.toString());
    task.put("status", state);
    if (text != null && status == RunStatus.FINISHED) {
      task.put(
          "artifacts",
          List.of(Map.of("artifactId", "answer", "name", "Answer", "parts", List.of(part(text)))));
    } else if (text != null) {
      state.put(
          "message",
          Map.of("messageId", runId + "-end", "role", "ROLE_AGENT", "parts", List.of(part(text))));
    }
    return task;
  }

  /** All texts of a message. Files and data are not read. */
  public static String textIn(JsonNode message) {
    return StreamSupport.stream(message.path("parts").spliterator(), false)
        .map(part -> part.path("text").asString(""))
        .filter(text -> !text.isBlank())
        .collect(Collectors.joining("\n"));
  }

  public static Map<String, Object> result(JsonNode id, Object result) {
    return answer(id, "result", result);
  }

  public static Map<String, Object> error(JsonNode id, int code, String message) {
    return answer(id, "error", Map.of("code", code, "message", message));
  }

  private static Map<String, Object> answer(JsonNode id, String name, Object value) {
    Map<String, Object> answer = new LinkedHashMap<>();
    answer.put("jsonrpc", "2.0");
    answer.put("id", id);
    answer.put(name, value);
    return answer;
  }

  private static Map<String, Object> part(String text) {
    return Map.of("text", text);
  }

  private static String stateOf(RunStatus status) {
    return "TASK_STATE_"
        + switch (status) {
          case QUEUED -> "SUBMITTED";
          case FINISHED -> "COMPLETED";
          case FAILED -> "FAILED";
          case STOPPED -> "CANCELED";
          default -> "WORKING";
        };
  }
}
