package com.provena.runtime.notice.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.notice.model.NewNoticeTarget;
import com.provena.runtime.notice.model.NoticeTarget;
import com.provena.runtime.notice.model.NoticeTargetView;
import com.provena.runtime.notice.repository.NoticeTargetRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lets an admin choose where people are told about decisions. */
@Service
public class NoticeTargetService {

  private static final int SHOWN_END = 4;

  private final NoticeTargetRepository noticeTargetRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;

  public NoticeTargetService(
      NoticeTargetRepository noticeTargetRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      SecretBox secretBox) {
    this.noticeTargetRepository = noticeTargetRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
  }

  @Transactional
  public void add(Caller caller, NewNoticeTarget request) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    byte[] address = secretBox.lockText(caller.tenantId(), request.address());
    NoticeTarget target =
        new NoticeTarget(UUID.randomUUID(), request.role(), request.kind(), address);
    noticeTargetRepository.save(caller.tenantId(), target);
    auditRepository.add(caller, "notice.add", request.role(), Map.of("kind", request.kind()));
  }

  @Transactional(readOnly = true)
  public List<NoticeTargetView> list(Caller caller) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    return noticeTargetRepository.findAll(caller.tenantId()).stream()
        .map(target -> view(caller.tenantId(), target))
        .toList();
  }

  @Transactional
  public void remove(Caller caller, UUID targetId) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    noticeTargetRepository.delete(caller.tenantId(), targetId);
    auditRepository.add(caller, "notice.remove", targetId.toString(), Map.of());
  }

  private NoticeTargetView view(UUID tenantId, NoticeTarget target) {
    String address = secretBox.unlockText(tenantId, target.lockedAddress());
    String shown =
        target.kind() == NoticeTarget.Kind.EMAIL
            ? address
            : "…" + address.substring(Math.max(0, address.length() - SHOWN_END));
    return new NoticeTargetView(target.targetId(), target.role(), target.kind(), shown);
  }
}
