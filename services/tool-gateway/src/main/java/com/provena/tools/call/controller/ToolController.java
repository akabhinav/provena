package com.provena.tools.call.controller;

import com.provena.contract.tool.ToolCallRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.security.Caller;
import com.provena.tools.call.service.ToolCallService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Receives tool calls from the agent runtime. */
@RestController
@RequestMapping("/internal/tool-calls")
public class ToolController {

  private final ToolCallService toolCallService;

  public ToolController(ToolCallService toolCallService) {
    this.toolCallService = toolCallService;
  }

  @PostMapping
  public ToolOutcome call(Caller caller, @Valid @RequestBody ToolCallRequest request) {
    return toolCallService.call(caller, request);
  }
}
