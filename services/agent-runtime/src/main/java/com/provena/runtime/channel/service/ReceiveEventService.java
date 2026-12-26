package com.provena.runtime.channel.service;

import com.provena.platform.error.NotAllowedException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.InboundMail;
import com.provena.runtime.channel.model.OutsideEvent;
import com.provena.runtime.channel.repository.ChannelRepository;
import com.provena.runtime.channel.rules.SenderRules;
import com.provena.runtime.channel.rules.SignatureRules;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.ReplyTo;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.StartedRun;
import com.provena.runtime.run.service.StartRunService;
import com.provena.spec.SpecJson;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Turns an outside event into a run, after checking who sent it. */
@Service
public class ReceiveEventService {

  private final ChannelRepository channelRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;
  private final StartRunService startRunService;
  private final WhatsAppService whatsAppService;

  public ReceiveEventService(
      ChannelRepository channelRepository,
      TenantSession tenantSession,
      SecretBox secretBox,
      StartRunService startRunService,
      WhatsAppService whatsAppService) {
    this.channelRepository = channelRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
    this.startRunService = startRunService;
    this.whatsAppService = whatsAppService;
  }

  /** Returns what the sender needs to hear. Most only look at the status code. */
  public Map<String, Object> receive(UUID channelId, OutsideEvent event) {
    UUID tenantId =
        channelRepository
            .findTenant(channelId)
            .orElseThrow(() -> new NotFoundException("The channel"));
    Channel channel =
        tenantSession
            .inTransaction(tenantId, () -> channelRepository.find(tenantId, channelId))
            .orElseThrow(() -> new NotFoundException("The channel"));
    String secret = secretBox.unlockText(tenantId, channel.lockedSecret());
    SignatureRules.requireValid(channel.kind(), secret, event, Instant.now());
    return switch (channel.kind()) {
      case WEBHOOK -> start(tenantId, channel, webhookRun(channel, event));
      case EMAIL -> receiveMail(tenantId, channel, SpecJson.read(event.body(), InboundMail.class));
      case A2A, WEBSITE -> throw new NotFoundException("The channel");
      case SLACK -> receiveSlack(tenantId, channel, SpecJson.MAPPER.readTree(event.body()));
      case WHATSAPP -> {
        whatsAppService.receive(tenantId, channel, SpecJson.MAPPER.readTree(event.body()));
        yield Map.of();
      }
    };
  }

  private Map<String, Object> start(UUID tenantId, Channel channel, NewRun run) {
    StartedRun started =
        startRunService.start(Caller.service(tenantId, "channel-" + channel.name()), run);
    return Map.of("runId", started.runId(), "isNew", started.isNew());
  }

  private NewRun webhookRun(Channel channel, OutsideEvent event) {
    // Without an ID from the sender, the same body counts as the same event.
    String id =
        event.eventId() == null ? SignatureRules.sign("body", event.body()) : event.eventId();
    return newRun(channel, id, event.body(), null);
  }

  private Map<String, Object> receiveMail(UUID tenantId, Channel channel, InboundMail mail) {
    String sender =
        SenderRules.addressIn(mail.from())
            .filter(address -> SenderRules.isAllowed(address, channel.allowedSenders()))
            .orElseThrow(
                () -> new NotAllowedException("This sender is not on the list of the channel"));
    String input = "From: " + mail.from() + "\nSubject: " + mail.subject() + "\n\n" + mail.text();
    ReplyTo replyTo = new ReplyTo(channel.channelId(), sender, mail.subject());
    return start(tenantId, channel, newRun(channel, mail.messageId(), input, replyTo));
  }

  private Map<String, Object> receiveSlack(UUID tenantId, Channel channel, JsonNode body) {
    if ("url_verification".equals(body.path("type").asString(""))) {
      return Map.of("challenge", body.path("challenge").asString());
    }
    JsonNode message = body.path("event");
    // Our own answers come back as events too. Reacting to them would never end.
    if (message.has("bot_id") || message.path("text").asString("").isBlank()) {
      return Map.of();
    }
    String thread = message.path("thread_ts").asString(message.path("ts").asString(null));
    ReplyTo replyTo = new ReplyTo(channel.channelId(), message.path("channel").asString(), thread);
    String text = message.path("text").asString();
    return start(
        tenantId, channel, newRun(channel, body.path("event_id").asString(), text, replyTo));
  }

  private NewRun newRun(Channel channel, String eventId, String input, @Nullable ReplyTo replyTo) {
    RunOrigin origin = RunOrigin.valueOf(channel.kind().name());
    String eventKey = channel.channelId() + ":" + eventId;
    return new NewRun(channel.agentId(), origin, eventKey, input, true, false, null, replyTo);
  }
}
