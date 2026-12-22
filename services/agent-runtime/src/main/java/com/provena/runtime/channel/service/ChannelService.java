package com.provena.runtime.channel.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.ChannelView;
import com.provena.runtime.channel.model.NewChannel;
import com.provena.runtime.channel.repository.ChannelRepository;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Connects agents to webhooks, email and Slack. */
@Service
public class ChannelService {

  private static final int SECRET_BYTES = 32;

  /** Anybody may send to a channel, so its secret must be too long to guess. Slack uses 32. */
  private static final int SHORTEST_SECRET = 32;

  private final ChannelRepository channelRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;

  public ChannelService(
      ChannelRepository channelRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      SecretBox secretBox) {
    this.channelRepository = channelRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
  }

  @Transactional
  public ChannelView add(Caller caller, NewChannel request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    if (request.kind() == Channel.Kind.SLACK
        && (request.signingSecret() == null || request.botToken() == null)) {
      throw new InvalidRequestException("Slack needs its signing secret and a bot token");
    }
    if (request.signingSecret() != null && request.signingSecret().length() < SHORTEST_SECRET) {
      throw new InvalidRequestException("The signing secret needs at least 32 characters");
    }
    UUID tenantId = caller.tenantId();
    tenantSession.open(tenantId);
    String secret = request.signingSecret() == null ? newSecret() : request.signingSecret();
    Channel channel =
        new Channel(
            UUID.randomUUID(),
            request.agentId(),
            request.kind(),
            request.name(),
            secretBox.lockText(tenantId, secret),
            request.botToken() == null ? null : secretBox.lockText(tenantId, request.botToken()),
            request.allowedSenders() == null ? List.of() : request.allowedSenders());
    channelRepository.save(tenantId, channel);
    auditRepository.add(
        caller, "channel.add", channel.channelId().toString(), Map.of("kind", channel.kind()));
    return view(channel, request.signingSecret() == null ? secret : null);
  }

  @Transactional(readOnly = true)
  public List<ChannelView> list(Caller caller) {
    tenantSession.open(caller.tenantId());
    return channelRepository.findAll(caller.tenantId()).stream()
        .map(channel -> view(channel, null))
        .toList();
  }

  @Transactional
  public void remove(Caller caller, UUID channelId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    if (!channelRepository.delete(caller.tenantId(), channelId)) {
      throw new NotFoundException("The channel");
    }
    auditRepository.add(caller, "channel.remove", channelId.toString(), Map.of());
  }

  private ChannelView view(Channel channel, @Nullable String secret) {
    return new ChannelView(
        channel.channelId(),
        channel.agentId(),
        channel.kind(),
        channel.name(),
        "/v1/hooks/" + channel.channelId(),
        secret);
  }

  private String newSecret() {
    byte[] bytes = new byte[SECRET_BYTES];
    new SecureRandom().nextBytes(bytes);
    return HexFormat.of().formatHex(bytes);
  }
}
