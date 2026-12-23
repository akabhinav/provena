package com.provena.runtime.channel.service;

import com.provena.platform.error.NotAllowedException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.repository.ChannelRepository;
import com.provena.runtime.channel.rules.A2aRules;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.service.ReadRunsService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.run.service.StartRunService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Lets agents of other platforms give work to one of our agents (Agent2Agent protocol). */
@Service
public class OtherAgentService {

  private static final int LONGEST_TEXT = 100_000;
  private static final int LONGEST_ID = 200;
  private static final Duration LONGEST_WAIT = Duration.ofSeconds(25);
  private static final Duration BETWEEN_LOOKS = Duration.ofMillis(500);

  private final ChannelRepository channelRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;
  private final StartRunService startRunService;
  private final ReadRunsService readRunsService;
  private final RunContentService contentService;

  public OtherAgentService(
      ChannelRepository channelRepository,
      TenantSession tenantSession,
      SecretBox secretBox,
      StartRunService startRunService,
      ReadRunsService readRunsService,
      RunContentService contentService) {
    this.channelRepository = channelRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
    this.startRunService = startRunService;
    this.readRunsService = readRunsService;
    this.contentService = contentService;
  }

  /** Everybody may read the card, so it says only what the channel is called. */
  public Map<String, Object> card(UUID channelId, String address) {
    String name = find(channelId).channel().name();
    return A2aRules.card(
        name, "Takes a task in plain words. A person may have to approve.", address);
  }

  public Map<String, Object> receive(
      UUID channelId, @Nullable String secret, @Nullable String version, JsonNode body) {
    Door door = find(channelId);
    requireSecret(door, secret);
    JsonNode id = body.path("id");
    if (!A2aRules.VERSION.equals(version)) {
      return A2aRules.error(id, A2aRules.NO_SUCH_VERSION, "This agent speaks only version 1.0");
    }
    JsonNode params = body.path("params");
    return switch (body.path("method").asString("")) {
      case "SendMessage" -> start(door, id, params);
      case "GetTask" -> look(door, id, params);
      case "CancelTask" ->
          A2aRules.error(id, A2aRules.CANNOT_CANCEL, "Only a person can stop this task");
      case "SendStreamingMessage", "SubscribeToTask" ->
          A2aRules.error(id, A2aRules.NOT_SUPPORTED, "This agent does not stream");
      default -> A2aRules.error(id, A2aRules.NO_SUCH_METHOD, "Method not found");
    };
  }

  private Map<String, Object> start(Door door, JsonNode id, JsonNode params) {
    JsonNode message = params.path("message");
    String text = A2aRules.textIn(message);
    String messageId = message.path("messageId").asString("");
    if (!message.path("taskId").asString("").isEmpty()) {
      return A2aRules.error(
          id, A2aRules.NOT_SUPPORTED, "Send a new message with the same contextId instead");
    }
    UUID contextId = contextIn(message);
    if (text.isBlank()
        || text.length() > LONGEST_TEXT
        || messageId.isEmpty()
        || messageId.length() > LONGEST_ID
        || contextId == null) {
      return A2aRules.error(
          id, A2aRules.BAD_PARAMS, "Send a messageId, a text, and only a contextId from here");
    }
    UUID runId =
        startRunService.start(callerOf(door), newRun(door, messageId, text, contextId)).runId();
    boolean isInAHurry = params.path("configuration").path("returnImmediately").asBoolean(false);
    RunRow row = isInAHurry ? find(door, runId) : waitForEnd(door, runId);
    return A2aRules.result(id, Map.of("task", taskOf(door, row)));
  }

  private static NewRun newRun(Door door, String messageId, String text, UUID contextId) {
    return new NewRun(
        door.channel().agentId(),
        RunOrigin.A2A,
        door.channel().channelId() + ":" + messageId,
        text,
        true,
        false,
        contextId,
        null);
  }

  private Map<String, Object> look(Door door, JsonNode id, JsonNode params) {
    try {
      UUID runId = UUID.fromString(params.path("id").asString(""));
      return A2aRules.result(id, taskOf(door, find(door, runId)));
    } catch (IllegalArgumentException | NotFoundException unknown) {
      return A2aRules.error(id, A2aRules.NO_SUCH_TASK, "Task not found");
    }
  }

  /** The protocol waits by default. A person may take days, so it gets the task before that. */
  private RunRow waitForEnd(Door door, UUID runId) {
    Instant end = Instant.now().plus(LONGEST_WAIT);
    RunRow row = find(door, runId);
    while (!row.status().isOver() && Instant.now().isBefore(end)) {
      try {
        Thread.sleep(BETWEEN_LOOKS);
      } catch (InterruptedException stopped) {
        Thread.currentThread().interrupt();
        return row;
      }
      row = find(door, runId);
    }
    return row;
  }

  /** The caller has no role, so it sees only the runs that came through its own channel. */
  private RunRow find(Door door, UUID runId) {
    return readRunsService.requireVisible(callerOf(door), runId);
  }

  private Map<String, Object> taskOf(Door door, RunRow run) {
    String text =
        run.answer() == null ? run.reason() : contentService.load(door.tenantId(), run.answer());
    UUID contextId = run.conversationId() == null ? run.runId() : run.conversationId();
    return A2aRules.task(run.runId(), contextId, run.status(), text);
  }

  private Door find(UUID channelId) {
    UUID tenantId =
        channelRepository
            .findTenant(channelId)
            .orElseThrow(() -> new NotFoundException("The channel"));
    return tenantSession
        .inTransaction(tenantId, () -> channelRepository.find(tenantId, channelId))
        .filter(channel -> channel.kind() == Channel.Kind.A2A)
        .map(channel -> new Door(tenantId, channel))
        .orElseThrow(() -> new NotFoundException("The channel"));
  }

  private void requireSecret(Door door, @Nullable String secret) {
    byte[] known =
        ("Bearer " + secretBox.unlockText(door.tenantId(), door.channel().lockedSecret()))
            .getBytes(StandardCharsets.UTF_8);
    byte[] given = String.valueOf(secret).getBytes(StandardCharsets.UTF_8);
    // This comparison always takes the same time, so nobody can guess the secret letter by letter.
    if (!MessageDigest.isEqual(known, given)) {
      throw new NotAllowedException("The secret is missing or wrong");
    }
  }

  private static Caller callerOf(Door door) {
    return Caller.service(door.tenantId(), "channel-" + door.channel().channelId());
  }

  private static @Nullable UUID contextIn(JsonNode message) {
    String context = message.path("contextId").asString("");
    try {
      return context.isEmpty() ? UUID.randomUUID() : UUID.fromString(context);
    } catch (IllegalArgumentException notOurs) {
      return null;
    }
  }

  private record Door(UUID tenantId, Channel channel) {}
}
