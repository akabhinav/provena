package com.provena.tools.connection.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.ToolDescription;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.model.ToolChange;
import com.provena.tools.connection.repository.ToolRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lists tools, and lets an admin set how risky each one is. */
@Service
public class ToolListService {

  private final ToolRepository toolRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public ToolListService(
      ToolRepository toolRepository, AuditRepository auditRepository, TenantSession tenantSession) {
    this.toolRepository = toolRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  @Transactional(readOnly = true)
  public List<Tool> list(UUID tenantId) {
    tenantSession.open(tenantId);
    return toolRepository.findAll(tenantId);
  }

  public List<ToolDescription> describeAll(UUID tenantId) {
    return tenantSession.inTransaction(tenantId, () -> toolRepository.findAll(tenantId)).stream()
        .map(Tool::describe)
        .toList();
  }

  @Transactional
  public void change(Caller caller, String name, ToolChange change) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    if (!toolRepository.change(caller.tenantId(), name, change)) {
      throw new NotFoundException("The tool " + name);
    }
    auditRepository.add(caller, "tool.change", name, Map.of("risk", change.risk()));
  }
}
