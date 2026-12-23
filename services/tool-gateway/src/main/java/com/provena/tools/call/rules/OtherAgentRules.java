package com.provena.tools.call.rules;

import com.provena.platform.error.InvalidRequestException;
import com.provena.spec.ToolRisk;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * Reads and writes the messages of the Agent2Agent protocol. It speaks version 1.0, and 0.3 with
 * agents that are not newer.
 */
public final class OtherAgentRules {

  public static final String NEW = "1.0";
  public static final String OLD = "0.3";
  public static final String ASK = "ask";
  public static final String CHECK = "check";

  private static final int LONGEST_DESCRIPTION = 2_000;
  private static final Set<String> STILL_WORKING = Set.of("submitted", "working");

  private OtherAgentRules() {}

  /**
   * Finds out from its card where the agent listens, and what it can do.
   *
   * @param isAllowed says which addresses may get our secret. A card alone must not decide that
   */
  public static List<Tool> toolsIn(
      JsonNode card, Connection connection, Predicate<String> isAllowed) {
    Place place = placeIn(card, isAllowed);
    String about = shorten(descriptionOf(card));
    return List.of(
        tool(connection, place, ASK, about),
        tool(
            connection,
            place,
            CHECK,
            "Looks how far a task is that " + connection.name() + ".ask started."));
  }

  public static Map<String, Object> askRequest(
      String version, UUID messageId, Map<String, Object> arguments) {
    boolean isNew = NEW.equals(version);
    Map<String, Object> part = new LinkedHashMap<>();
    if (!isNew) {
      part.put("kind", "text");
    }
    part.put("text", String.valueOf(arguments.get("message")));
    Map<String, Object> message = new LinkedHashMap<>();
    if (!isNew) {
      message.put("kind", "message");
    }
    message.put("messageId", messageId.toString());
    message.put("role", isNew ? "ROLE_USER" : "user");
    message.put("parts", List.of(part));
    if (arguments.get("task_id") instanceof String taskId && !taskId.isBlank()) {
      message.put("taskId", taskId);
    }
    Map<String, Object> how = isNew ? Map.of("returnImmediately", true) : Map.of("blocking", false);
    return call(
        isNew ? "SendMessage" : "message/send", Map.of("message", message, "configuration", how));
  }

  public static Map<String, Object> checkRequest(String version, String taskId) {
    return call(NEW.equals(version) ? "GetTask" : "tasks/get", Map.of("id", taskId));
  }

  /** An agent may answer at once with a message, or with a task that it goes on working on. */
  public static Answer read(JsonNode result) {
    JsonNode message = result.path("message");
    if (message.isObject()) {
      return new Answer("completed", textIn(message), "");
    }
    JsonNode task = result.path("task").isObject() ? result.path("task") : result;
    if ("message".equals(task.path("kind").asString(""))) {
      return new Answer("completed", textIn(task), "");
    }
    String state =
        task.path("status")
            .path("state")
            .asString("unknown")
            .replaceFirst("^TASK_STATE_", "")
            .toLowerCase(Locale.ROOT)
            .replace('-', '_');
    String text =
        StreamSupport.stream(task.path("artifacts").spliterator(), false)
            .map(OtherAgentRules::textIn)
            .filter(part -> !part.isBlank())
            .collect(Collectors.joining("\n"));
    String said = textIn(task.path("status").path("message"));
    return new Answer(state, text.isBlank() ? said : text, task.path("id").asString(""));
  }

  private static Place placeIn(JsonNode card, Predicate<String> isAllowed) {
    List<Place> places = new ArrayList<>();
    for (JsonNode one : card.path("supportedInterfaces")) {
      if ("JSONRPC".equals(one.path("protocolBinding").asString(""))) {
        places.add(new Place(one.path("url").asString(""), versionOf(one.path("protocolVersion"))));
      }
    }
    if (card.path("url").isString()
        && "JSONRPC".equals(card.path("preferredTransport").asString("JSONRPC"))) {
      places.add(new Place(card.path("url").asString(), OLD));
    }
    return places.stream()
        .filter(place -> place.version() != null)
        .filter(place -> isAllowed.test(place.address()))
        .findFirst()
        .orElseThrow(() ->
            new InvalidRequestException(
                "This agent does not offer JSON-RPC in version 1.0 or 0.3 on the same host"));
  }

  private static @Nullable String versionOf(JsonNode version) {
    String text = version.asString("");
    return text.startsWith("1.") ? NEW : text.startsWith("0.3") ? OLD : null;
  }

  private static String descriptionOf(JsonNode card) {
    String skills =
        StreamSupport.stream(card.path("skills").spliterator(), false)
            .map(skill ->
                "- "
                    + skill.path("name").asString("")
                    + ": "
                    + skill.path("description").asString(""))
            .collect(Collectors.joining("\n"));
    return "Asks an agent of another company or platform: "
        + card.path("name").asString("")
        + ". "
        + card.path("description").asString("")
        + (skills.isEmpty() ? "" : "\nIt can do this:\n" + skills);
  }

  private static Tool tool(Connection connection, Place place, String name, String about) {
    boolean isAsk = ASK.equals(name);
    Map<String, Object> message = field("Everything that it needs to know. It sees nothing else");
    Map<String, Object> taskId =
        field(isAsk ? "Only to go on with an earlier task" : "The task_id from the answer");
    Map<String, Object> schema =
        Map.of(
            "type",
            "object",
            "properties",
            isAsk ? Map.of("message", message, "task_id", taskId) : Map.of("task_id", taskId),
            "required",
            List.of(isAsk ? "message" : "task_id"));
    Tool.Route route =
        new Tool.Route(place.version(), place.address(), List.of(), null, null, name);
    return new Tool(
        connection.name() + "." + name,
        connection.connectionId(),
        about,
        schema,
        isAsk ? ToolRisk.WRITE : ToolRisk.READ,
        true,
        null,
        route);
  }

  private static Map<String, Object> field(String description) {
    return Map.of("type", "string", "description", description);
  }

  private static Map<String, Object> call(String method, Map<String, Object> params) {
    return Map.of(
        "jsonrpc", "2.0", "id", UUID.randomUUID().toString(), "method", method, "params", params);
  }

  private static String textIn(JsonNode message) {
    return StreamSupport.stream(message.path("parts").spliterator(), false)
        .map(part ->
            part.has("data") ? part.path("data").toString() : part.path("text").asString(""))
        .filter(text -> !text.isBlank())
        .collect(Collectors.joining("\n"));
  }

  private static String shorten(String text) {
    return text.length() > LONGEST_DESCRIPTION ? text.substring(0, LONGEST_DESCRIPTION) : text;
  }

  private record Place(String address, @Nullable String version) {}

  /** What the other agent said, and whether it still works on the task. */
  public record Answer(String state, String text, String taskId) {
    public boolean isStillWorking() {
      return STILL_WORKING.contains(state) && !taskId.isEmpty();
    }

    public boolean isRefused() {
      return Set.of("failed", "rejected", "canceled").contains(state);
    }

    public Map<String, Object> asResult() {
      return Map.of("state", state, "text", text, "task_id", taskId);
    }
  }
}
