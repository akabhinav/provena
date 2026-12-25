package com.provena.runtime.value.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.value.model.AgentValue;
import com.provena.runtime.value.model.WorkByHand;
import com.provena.runtime.value.model.WorkDone;
import com.provena.runtime.value.repository.ValueRepository;
import com.provena.runtime.value.rules.ValueRules;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Shows how much time and money the agents of a company saved. */
@Service
public class ValueService {

  private static final int MOST_DAYS = 90;

  private final ValueRepository valueRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public ValueService(
      ValueRepository valueRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.valueRepository = valueRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public List<AgentValue> read(Caller caller, int days) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    Instant from = Instant.now().minus(Duration.ofDays(Math.clamp(days, 1, MOST_DAYS)));
    return tenantSession.inTransaction(
        tenantId,
        () -> {
          Map<UUID, WorkByHand> byHand = valueRepository.findAllByHand(tenantId);
          return valueRepository.countWork(tenantId, from).stream()
              .map(work -> toValue(work, byHand.get(work.agentId())))
              .toList();
        });
  }

  /** The numbers decide how good an agent looks, so the audit log keeps who entered them. */
  public void saveByHand(Caller caller, UUID agentId, WorkByHand byHand) {
    RoleRules.requireAny(caller, Roles.MANAGER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    tenantSession.inTransaction(
        tenantId,
        () -> {
          valueRepository.saveByHand(tenantId, agentId, byHand, caller.userId());
          auditRepository.add(
              caller,
              "value.change",
              agentId.toString(),
              Map.of(
                  "minutesPerCase", byHand.minutesPerCase(),
                  "minutesPerApproval", byHand.minutesPerApproval(),
                  "costPerHour", byHand.costPerHour(),
                  "currency", byHand.currency()));
        });
  }

  /** Two currencies cannot be taken off from each other, so such numbers do not count. */
  private static AgentValue toValue(WorkDone work, @Nullable WorkByHand byHand) {
    return byHand == null || !byHand.currency().equals(work.currency())
        ? new AgentValue(work, null, null)
        : new AgentValue(work, byHand, ValueRules.savedBy(work, byHand));
  }
}
