package com.provena.runtime.notice.service;

import com.provena.platform.secret.SecretBox;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.notice.client.MailClient;
import com.provena.runtime.notice.client.SlackClient;
import com.provena.runtime.notice.model.Notice;
import com.provena.runtime.notice.model.NoticeTarget;
import com.provena.runtime.notice.repository.NoticeTargetRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Tells the people with a role that something needs them. */
@Service
public class NotifyService {

  private static final Logger log = LoggerFactory.getLogger(NotifyService.class);

  private final NoticeTargetRepository noticeTargetRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;
  private final MailClient mailClient;
  private final SlackClient slackClient;
  private final String studioUrl;

  public NotifyService(
      NoticeTargetRepository noticeTargetRepository,
      TenantSession tenantSession,
      SecretBox secretBox,
      MailClient mailClient,
      SlackClient slackClient,
      @Value("${provena.studio-url}") String studioUrl) {
    this.noticeTargetRepository = noticeTargetRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
    this.mailClient = mailClient;
    this.slackClient = slackClient;
    this.studioUrl = studioUrl;
  }

  /** The card is already in the studio, so a failed message is logged and does not stop the run. */
  public void notifyRole(UUID tenantId, String role, Notice notice) {
    List<NoticeTarget> targets =
        tenantSession.inTransaction(tenantId, () -> noticeTargetRepository.findAll(tenantId));
    targets.stream()
        .filter(target -> target.role().equals(role))
        .forEach(target -> sendOne(tenantId, target, notice));
  }

  private void sendOne(UUID tenantId, NoticeTarget target, Notice notice) {
    String address = secretBox.unlockText(tenantId, target.lockedAddress());
    String text = notice.text() + "\n\n" + studioUrl + notice.path();
    try {
      switch (target.kind()) {
        case EMAIL -> mailClient.send(address, notice.title(), text);
        case SLACK -> slackClient.sendToWebhook(address, notice.title() + "\n" + text);
      }
    } catch (RuntimeException failure) {
      log.warn("A notice to {} could not be sent", target.targetId(), failure);
    }
  }
}
