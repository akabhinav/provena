package com.provena.tools.call.controller;

import com.provena.contract.tool.RunContext;
import com.provena.contract.tool.ToolCallRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.security.Caller;
import com.provena.platform.security.SandboxRun;
import com.provena.spec.RunMode;
import com.provena.tools.call.service.ToolCallService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets a custom agent in a sandbox ask for its tools. The same policy applies. */
@RestController
@RequestMapping("/sandbox/tools/{name}/invoke")
public class SandboxToolController {

  private final ToolCallService toolCallService;

  public SandboxToolController(ToolCallService toolCallService) {
    this.toolCallService = toolCallService;
  }

  @PostMapping
  public ToolOutcome invoke(
      Caller caller,
      SandboxRun run,
      @PathVariable String name,
      @Valid @RequestBody SandboxToolCall call) {
    RunContext context =
        new RunContext(
            run.runId(),
            run.agentId(),
            run.version(),
            run.mode(),
            true,
            run.parentAgentId(),
            run.parentVersion());
    // The container's own key is tied to its run, so it cannot touch the calls of another run.
    String callId = run.runId() + ":sandbox:" + call.key();
    ToolCallRequest.Rehearsal rehearsal =
        run.mode() == RunMode.TEST ? new ToolCallRequest.Rehearsal(Map.of(), false) : null;
    return toolCallService.call(
        caller,
        new ToolCallRequest(callId, name, call.arguments(), context, true, null, rehearsal));
  }

  /** The key stays the same when the container tries again. */
  public record SandboxToolCall(@NotBlank String key, @NotNull Map<String, Object> arguments) {}
}
