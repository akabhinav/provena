package com.provena.models.completion.controller;

import com.provena.models.completion.model.DailyUsage;
import com.provena.models.completion.model.ModelSettings.TokenLimits;
import com.provena.models.completion.service.ReadUsageService;
import com.provena.models.completion.service.TokenLimitService;
import com.provena.platform.security.Caller;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Shows what a company has used, and lets an admin change its limits. */
@RestController
@RequestMapping("/v1/usage")
public class UsageController {

  private final ReadUsageService readUsageService;
  private final TokenLimitService tokenLimitService;

  public UsageController(ReadUsageService readUsageService, TokenLimitService tokenLimitService) {
    this.readUsageService = readUsageService;
    this.tokenLimitService = tokenLimitService;
  }

  @GetMapping
  public List<DailyUsage> daily(Caller caller, @RequestParam(defaultValue = "30") int days) {
    return readUsageService.daily(caller.tenantId(), days);
  }

  @GetMapping("/limits")
  public TokenLimits limits(Caller caller) {
    return tokenLimitService.limitsOf(caller.tenantId());
  }

  @PutMapping("/limits")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changeLimits(Caller caller, @RequestBody TokenLimits limits) {
    tokenLimitService.change(caller, limits);
  }
}
