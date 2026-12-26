package com.provena.runtime.channel.service;

import com.provena.platform.secret.SecretBox;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.repository.ChannelRepository;
import com.provena.runtime.notice.client.MailClient;
import com.provena.runtime.notice.client.SlackClient;
import com.provena.runtime.run.model.ReplyTo;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.service.RunContentService;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Sends an answer back to where the question came from. */
@Service
public class ReplyService {

  private final ChannelRepository channelRepository;
  private final RunContentService contentService;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;
  private final MailClient mailClient;
  private final SlackClient slackClient;
  private final WhatsAppService whatsAppService;

  public ReplyService(
      ChannelRepository channelRepository,
      RunContentService contentService,
      TenantSession tenantSession,
      SecretBox secretBox,
      MailClient mailClient,
      SlackClient slackClient,
      WhatsAppService whatsAppService) {
    this.channelRepository = channelRepository;
    this.contentService = contentService;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
    this.mailClient = mailClient;
    this.slackClient = slackClient;
    this.whatsAppService = whatsAppService;
  }

  public void reply(RunPlan plan, RunResult result) {
    ReplyTo replyTo = plan.replyTo();
    UUID tenantId = plan.tenantId();
    Optional<Channel> channel =
        tenantSession.inTransaction(
            tenantId, () -> channelRepository.find(tenantId, replyTo.channelId()));
    if (channel.isEmpty()) {
      return;
    }
    String text =
        result.answer() == null
            ? sorryIn(channel.get().kind())
            : contentService.load(tenantId, result.answer());
    switch (channel.get().kind()) {
      case EMAIL -> mailClient.send(replyTo.address(), "Re: " + replyTo.thread(), text);
      case SLACK -> {
        String botToken = secretBox.unlockText(tenantId, channel.get().lockedBotToken());
        slackClient.reply(botToken, replyTo.address(), replyTo.thread(), text);
      }
      case WHATSAPP -> whatsAppService.reply(tenantId, channel.get(), replyTo.address(), text);
      case WEBHOOK -> {}
    }
  }

  /** A stranger has no colleague in Provena. */
  private static String sorryIn(Channel.Kind kind) {
    return kind == Channel.Kind.WHATSAPP
        ? "Sorry, I could not finish this. Please try again later."
        : "Sorry, I could not finish this. A colleague can see why in Provena.";
  }
}
