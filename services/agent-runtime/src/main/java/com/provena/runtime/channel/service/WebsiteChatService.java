package com.provena.runtime.channel.service;

import com.provena.platform.error.NotFoundException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.ChatWindow;
import com.provena.runtime.channel.model.VisitorAnswer;
import com.provena.runtime.channel.model.VisitorCounts;
import com.provena.runtime.channel.model.VisitorMessage;
import com.provena.runtime.channel.repository.ChannelRepository;
import com.provena.runtime.channel.repository.VisitorRepository;
import com.provena.runtime.channel.rules.WebsiteRules;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.service.ReadRunsService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.run.service.StartRunService;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets visitors of a website talk with an agent. They are strangers, so they have no roles. */
@Service
public class WebsiteChatService {

  private static final int MOST_IN_A_MINUTE = 10;
  private static final int WAIT_A_MINUTE = 60;
  private static final int WAIT_AN_HOUR = 3_600;

  private final ChannelRepository channelRepository;
  private final VisitorRepository visitorRepository;
  private final TenantSession tenantSession;
  private final StartRunService startRunService;
  private final ReadRunsService readRunsService;
  private final RunContentService contentService;

  public WebsiteChatService(
      ChannelRepository channelRepository,
      VisitorRepository visitorRepository,
      TenantSession tenantSession,
      StartRunService startRunService,
      ReadRunsService readRunsService,
      RunContentService contentService) {
    this.channelRepository = channelRepository;
    this.visitorRepository = visitorRepository;
    this.tenantSession = tenantSession;
    this.startRunService = startRunService;
    this.readRunsService = readRunsService;
    this.contentService = contentService;
  }

  public ChatWindow window(UUID channelId) {
    Channel channel = find(channelId).channel();
    return new ChatWindow(channel.name(), channel.allowedSenders());
  }

  public VisitorAnswer send(UUID channelId, String key, VisitorMessage message) {
    Door door = find(channelId);
    String visitor = WebsiteRules.visitorOf(channelId, key);
    stopIfTooMany(door, visitor);
    NewRun run =
        new NewRun(
            door.channel().agentId(),
            RunOrigin.WEBSITE,
            channelId + ":" + visitor + ":" + message.messageId(),
            message.text(),
            true,
            // The run stands for a stranger: tools that need a role stay closed.
            true,
            WebsiteRules.talkOf(visitor, message.talkId()),
            null);
    UUID runId = startRunService.start(callerOf(door, visitor), run).runId();
    return new VisitorAnswer(runId, VisitorAnswer.State.WORKING, null);
  }

  public VisitorAnswer look(UUID channelId, String key, UUID runId) {
    Door door = find(channelId);
    Caller caller = callerOf(door, WebsiteRules.visitorOf(channelId, key));
    RunRow run = readRunsService.requireVisible(caller, runId);
    VisitorAnswer.State state = WebsiteRules.stateOf(run.status());
    boolean hasText = state == VisitorAnswer.State.ANSWERED && run.answer() != null;
    String text =
        hasText
            ? WebsiteRules.withoutSources(contentService.load(door.tenantId(), run.answer()))
            : null;
    return new VisitorAnswer(runId, state, text);
  }

  private void stopIfTooMany(Door door, String visitor) {
    Channel channel = door.channel();
    VisitorCounts counts =
        tenantSession.inTransaction(
            door.tenantId(),
            () -> visitorRepository.count(door.tenantId(), channel.agentId(), visitor));
    if (counts.ofVisitorInMinute() >= MOST_IN_A_MINUTE) {
      throw new TryAgainLaterException(
          "That was a lot at once. Please wait a minute", WAIT_A_MINUTE);
    }
    if (channel.mostPerDay() != null && counts.ofAllInDay() >= channel.mostPerDay()) {
      throw new TryAgainLaterException(
          "The chat has too many visitors today. Please try again later", WAIT_AN_HOUR);
    }
  }

  private Door find(UUID channelId) {
    UUID tenantId =
        channelRepository
            .findTenant(channelId)
            .orElseThrow(() -> new NotFoundException("The chat"));
    return tenantSession
        .inTransaction(tenantId, () -> channelRepository.find(tenantId, channelId))
        .filter(channel -> channel.kind() == Channel.Kind.WEBSITE)
        .map(channel -> new Door(tenantId, channel))
        .orElseThrow(() -> new NotFoundException("The chat"));
  }

  private static Caller callerOf(Door door, String visitor) {
    return new Caller(door.tenantId(), visitor, "Website visitor", Set.of());
  }

  private record Door(UUID tenantId, Channel channel) {}
}
