package com.provena.runtime.value.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.value.model.AgentValue;
import com.provena.runtime.value.model.WorkByHand;
import com.provena.runtime.value.service.ValueService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What the agents are worth to the company. */
@RestController
@RequestMapping("/v1")
public class ValueController {

  private final ValueService valueService;

  public ValueController(ValueService valueService) {
    this.valueService = valueService;
  }

  @GetMapping("/value")
  public List<AgentValue> read(Caller caller, @RequestParam(defaultValue = "30") int days) {
    return valueService.read(caller, days);
  }

  @PutMapping("/agents/{agentId}/work-by-hand")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void save(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody WorkByHand request) {
    valueService.saveByHand(caller, agentId, request);
  }
}
