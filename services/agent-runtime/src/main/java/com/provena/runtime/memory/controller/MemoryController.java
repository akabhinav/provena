package com.provena.runtime.memory.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.memory.model.MemoryView;
import com.provena.runtime.memory.model.NewMemory;
import com.provena.runtime.memory.service.ManageMemoryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Shows people what an agent remembers, and lets them correct it. */
@RestController
@RequestMapping("/v1")
public class MemoryController {

  private final ManageMemoryService manageMemoryService;

  public MemoryController(ManageMemoryService manageMemoryService) {
    this.manageMemoryService = manageMemoryService;
  }

  @GetMapping("/agents/{agentId}/memories")
  public List<MemoryView> list(Caller caller, @PathVariable UUID agentId) {
    return manageMemoryService.list(caller, agentId);
  }

  @PostMapping("/agents/{agentId}/memories")
  @ResponseStatus(HttpStatus.CREATED)
  public MemoryView teach(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody NewMemory request) {
    return manageMemoryService.teach(caller, agentId, request);
  }

  @PostMapping("/memories/{memoryId}/confirm")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void confirm(Caller caller, @PathVariable UUID memoryId) {
    manageMemoryService.confirm(caller, memoryId);
  }

  @DeleteMapping("/memories/{memoryId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(Caller caller, @PathVariable UUID memoryId) {
    manageMemoryService.delete(caller, memoryId);
  }
}
