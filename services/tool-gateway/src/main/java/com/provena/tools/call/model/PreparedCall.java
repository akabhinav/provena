package com.provena.tools.call.model;

import com.provena.contract.tool.ToolCallRequest;
import com.provena.platform.security.Caller;
import com.provena.spec.ActionFingerprint;
import com.provena.spec.RunMode;
import com.provena.spec.SandboxNeeds;
import com.provena.spec.ToolGrant;
import com.provena.tools.connection.model.Tool;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A tool call that passed the first checks: the tool exists and the agent may use it. */
public record PreparedCall(
    Caller caller,
    ToolCallRequest request,
    Tool tool,
    ToolGrant grant,
    RunMode mode,
    @Nullable SandboxNeeds needs) {

  public UUID tenantId() {
    return caller.tenantId();
  }

  /** The amount that counts towards today's limit, or zero if this tool has none. */
  public BigDecimal amount() {
    return grant.actsAloneUpTo() == null
        ? BigDecimal.ZERO
        : Numbers.read(request.arguments().get(grant.actsAloneUpTo().field()))
            .orElse(BigDecimal.ZERO);
  }

  public String fingerprint(Map<String, Object> records) {
    return ActionFingerprint.of(
        tool.name(), Map.of("arguments", request.arguments(), "records", records));
  }
}
