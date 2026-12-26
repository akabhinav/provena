package com.provena.runtime.channel.service;

import com.provena.platform.error.NotAllowedException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.client.WhatsAppClient;
import com.provena.runtime.channel.client.WhatsAppClient.Sender;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.WhatsAppCheck;
import com.provena.runtime.channel.model.WhatsAppMessage;
import com.provena.runtime.channel.repository.ChannelRepository;
import com.provena.runtime.channel.repository.VisitorRepository;
import com.provena.runtime.channel.rules.WhatsAppRules;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.ReplyTo;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.service.StartRunService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Lets people talk with an agent in WhatsApp. They are strangers, so they have no roles. */
@Service
public class WhatsAppService {

  private final ChannelRepository channelRepository;
  private final VisitorRepository visitorRepository;
  private final VisitorLimitService visitorLimitService;
  private final StartRunService startRunService;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;
  private final WhatsAppClient whatsAppClient;

  public WhatsAppService(
      ChannelRepository channelRepository,
      VisitorRepository visitorRepository,
      VisitorLimitService visitorLimitService,
      StartRunService startRunService,
      TenantSession tenantSession,
      SecretBox secretBox,
      WhatsAppClient whatsAppClient) {
    this.channelRepository = channelRepository;
    this.visitorRepository = visitorRepository;
    this.visitorLimitService = visitorLimitService;
    this.startRunService = startRunService;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
    this.whatsAppClient = whatsAppClient;
  }

  /** Meta asks this once, when somebody enters our address there. */
  public String confirm(UUID channelId, WhatsAppCheck check) {
    UUID tenantId =
        channelRepository
            .findTenant(channelId)
            .orElseThrow(() -> new NotFoundException("The channel"));
    Channel channel =
        tenantSession
            .inTransaction(tenantId, () -> channelRepository.find(tenantId, channelId))
            .filter(found -> found.kind() == Channel.Kind.WHATSAPP)
            .orElseThrow(() -> new NotFoundException("The channel"));
    String secret = secretBox.unlockText(tenantId, channel.lockedSecret());
    byte[] expected = bytes(WhatsAppRules.checkWord(channelId, secret));
    if (!"subscribe".equals(check.mode())
        || !MessageDigest.isEqual(expected, bytes(check.token()))) {
      throw new NotAllowedException("The verify token is wrong");
    }
    return check.challenge();
  }

  /** The signature is already checked. If one message fails, Meta sends all of them again. */
  void receive(UUID tenantId, Channel channel, JsonNode event) {
    WhatsAppRules.messagesIn(event, channel.account()).stream()
        .filter(message -> isInvited(channel, message))
        .forEach(message -> receiveOne(tenantId, channel, message));
  }

  void reply(UUID tenantId, Channel channel, String address, String answer) {
    Sender sender = senderOf(tenantId, channel);
    WhatsAppRules.partsOf(answer).forEach(part -> whatsAppClient.send(sender, address, part));
  }

  private void receiveOne(UUID tenantId, Channel channel, WhatsAppMessage message) {
    if (message.text() == null) {
      reply(tenantId, channel, message.address(), "Sorry, I can only read text here.");
      return;
    }
    String visitor = WhatsAppRules.visitorOf(channel.channelId(), message.personId());
    visitorLimitService.stopIfTooMany(tenantId, channel, visitor);
    NewRun run =
        new NewRun(
            channel.agentId(),
            RunOrigin.WHATSAPP,
            channel.channelId() + ":" + message.messageId(),
            message.text(),
            true,
            // The run stands for a stranger: tools that need a role stay closed.
            true,
            talkOf(tenantId, channel, visitor),
            new ReplyTo(channel.channelId(), message.address(), null));
    Caller caller = new Caller(tenantId, visitor, "WhatsApp visitor", Set.of());
    if (startRunService.start(caller, run).isNew()) {
      whatsAppClient.showReading(senderOf(tenantId, channel), message.messageId());
    }
  }

  /** WhatsApp has no "new talk". After a day of silence, a new one begins. */
  private UUID talkOf(UUID tenantId, Channel channel, String visitor) {
    return tenantSession
        .inTransaction(
            tenantId, () -> visitorRepository.findLastTalk(tenantId, channel.agentId(), visitor))
        .orElseGet(UUID::randomUUID);
  }

  /** Without a list, everybody may write. */
  private static boolean isInvited(Channel channel, WhatsAppMessage message) {
    return channel.allowedSenders().isEmpty()
        || channel.allowedSenders().contains(message.address());
  }

  private Sender senderOf(UUID tenantId, Channel channel) {
    return new Sender(channel.account(), secretBox.unlockText(tenantId, channel.lockedBotToken()));
  }

  private static byte[] bytes(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }
}
