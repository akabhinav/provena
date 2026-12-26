package com.provena.models.completion.controller;

import com.provena.models.completion.model.MoneyLimit;
import com.provena.models.completion.model.MoneyState;
import com.provena.models.completion.service.MoneyLimitService;
import com.provena.platform.security.Caller;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Shows what the company spent this month, and lets an admin limit it. */
@RestController
@RequestMapping("/v1/usage/money")
public class MoneyLimitController {

  private final MoneyLimitService moneyLimitService;

  public MoneyLimitController(MoneyLimitService moneyLimitService) {
    this.moneyLimitService = moneyLimitService;
  }

  @GetMapping
  public MoneyState money(Caller caller) {
    return moneyLimitService.stateOf(caller.tenantId());
  }

  @PutMapping
  public MoneyState change(Caller caller, @Valid @RequestBody MoneyLimit limit) {
    return moneyLimitService.change(caller, limit);
  }

  @DeleteMapping
  public MoneyState remove(Caller caller) {
    return moneyLimitService.change(caller, null);
  }
}
