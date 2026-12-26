package com.provena.runtime.channel.service;

import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.VisitorCounts;
import com.provena.runtime.channel.repository.VisitorRepository;
import com.provena.runtime.run.model.RunOrigin;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Strangers may write as much as they like, but the company pays. So there is an end. */
@Service
public class VisitorLimitService {

  private static final int MOST_IN_A_MINUTE = 10;
  private static final int WAIT_A_MINUTE = 60;
  private static final int WAIT_AN_HOUR = 3_600;

  private final VisitorRepository visitorRepository;
  private final TenantSession tenantSession;

  public VisitorLimitService(VisitorRepository visitorRepository, TenantSession tenantSession) {
    this.visitorRepository = visitorRepository;
    this.tenantSession = tenantSession;
  }

  public void stopIfTooMany(UUID tenantId, Channel channel, String visitor) {
    RunOrigin origin = RunOrigin.valueOf(channel.kind().name());
    VisitorCounts counts =
        tenantSession.inTransaction(
            tenantId, () -> visitorRepository.count(tenantId, channel.agentId(), origin, visitor));
    if (counts.ofVisitorInMinute() >= MOST_IN_A_MINUTE) {
      throw new TryAgainLaterException(
          "That was a lot at once. Please wait a minute", WAIT_A_MINUTE);
    }
    if (channel.mostPerDay() != null && counts.ofAllInDay() >= channel.mostPerDay()) {
      throw new TryAgainLaterException(
          "The chat has too many visitors today. Please try again later", WAIT_AN_HOUR);
    }
  }
}
