package com.provena.models.completion.controller;

import com.provena.contract.completion.MoneyWarning;
import com.provena.models.completion.service.MoneyLimitService;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Hands the warnings to the service that can reach people. */
@RestController
@RequestMapping("/internal/money-warnings")
public class MoneyWarningController {

  private final MoneyLimitService moneyLimitService;

  public MoneyWarningController(MoneyLimitService moneyLimitService) {
    this.moneyLimitService = moneyLimitService;
  }

  @PostMapping
  public List<MoneyWarning> take() {
    return moneyLimitService.takeWarnings();
  }
}
