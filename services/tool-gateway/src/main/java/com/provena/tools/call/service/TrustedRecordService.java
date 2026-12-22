package com.provena.tools.call.service;

import com.provena.contract.tool.ToolCallRequest;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.RecordCheck;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.client.AppResult;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.repository.ToolRepository;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Reads the app's own records, so the policy never has to trust what an email or a model says. */
@Service
public class TrustedRecordService {

  private final ToolRepository toolRepository;
  private final TenantSession tenantSession;
  private final AppCallService appCallService;

  public TrustedRecordService(
      ToolRepository toolRepository, TenantSession tenantSession, AppCallService appCallService) {
    this.toolRepository = toolRepository;
    this.tenantSession = tenantSession;
    this.appCallService = appCallService;
  }

  /**
   * Returns one value for each check. A value is missing if its record cannot be read.
   *
   * <p>Records are read in order, and a record's own values replace the agent's. An invoice record
   * therefore names its purchase order; the agent cannot point the check at another one.
   */
  public Map<String, Object> read(PreparedCall call) {
    Map<String, Object> known = new HashMap<>(call.request().arguments());
    Map<String, Map<String, Object>> fetched = new HashMap<>();
    Map<String, Object> values = new LinkedHashMap<>();
    for (RecordCheck check : call.grant().verify()) {
      Map<String, Object> record =
          fetched.computeIfAbsent(check.recordTool(), tool -> fetch(call, tool, known));
      record.forEach(known::put);
      Object value = record.get(check.recordField());
      if (value != null) {
        values.put(check.record(), value);
      }
    }
    return values;
  }

  private Map<String, Object> fetch(PreparedCall call, String toolName, Map<String, Object> known) {
    if (call.request().rehearsal() != null) {
      return asRecord(call.request().rehearsal().answers().get(toolName));
    }
    Optional<Tool> tool =
        tenantSession.inTransaction(
            call.tenantId(), () -> toolRepository.find(call.tenantId(), toolName));
    if (tool.isEmpty() || tool.get().risk() != ToolRisk.READ) {
      return Map.of();
    }
    AppResult result = appCallService.send(readCall(call, tool.get(), known));
    return result.isDone() ? asRecord(result.data()) : Map.of();
  }

  private PreparedCall readCall(PreparedCall call, Tool tool, Map<String, Object> known) {
    Map<String, Object> arguments = new HashMap<>();
    if (tool.inputSchema().get("properties") instanceof Map<?, ?> fields) {
      fields.keySet().stream()
          .map(Object::toString)
          .filter(known::containsKey)
          .forEach(name -> arguments.put(name, known.get(name)));
    }
    ToolCallRequest request =
        new ToolCallRequest(
            call.request().callId() + ":record",
            tool.name(),
            arguments,
            call.request().run(),
            false,
            null,
            null);
    return new PreparedCall(call.caller(), request, tool, call.grant(), call.mode(), null);
  }

  private Map<String, Object> asRecord(@Nullable Object data) {
    Map<String, Object> record = new HashMap<>();
    if (data instanceof Map<?, ?> fields) {
      fields.forEach((name, value) -> record.put(name.toString(), value));
    }
    record.values().removeIf(Objects::isNull);
    return record;
  }
}
