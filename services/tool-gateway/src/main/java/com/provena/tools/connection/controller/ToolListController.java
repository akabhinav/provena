package com.provena.tools.connection.controller;

import com.provena.platform.security.Caller;
import com.provena.spec.ToolDescription;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.model.ToolChange;
import com.provena.tools.connection.service.ToolListService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Shows the tools of a company. */
@RestController
public class ToolListController {

  private final ToolListService toolListService;

  public ToolListController(ToolListService toolListService) {
    this.toolListService = toolListService;
  }

  @GetMapping("/v1/tools")
  public List<Tool> list(Caller caller) {
    return toolListService.list(caller.tenantId());
  }

  @PutMapping("/v1/tools/{name}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void change(
      Caller caller, @PathVariable String name, @Valid @RequestBody ToolChange change) {
    toolListService.change(caller, name, change);
  }

  /** The studio puts these descriptions into the signed release. */
  @GetMapping("/internal/tools")
  public ToolDescription[] describeAll(Caller caller) {
    return toolListService.describeAll(caller.tenantId()).toArray(ToolDescription[]::new);
  }
}
