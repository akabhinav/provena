package com.provena.runtime.notice.service;

import com.provena.contract.completion.MoneyLevel;
import com.provena.contract.completion.MoneyWarning;
import com.provena.platform.security.Roles;
import com.provena.runtime.notice.model.Notice;
import com.provena.runtime.run.client.ModelGatewayClient;
import java.math.RoundingMode;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Tells the admins before the money for models runs out, and when it did. */
@Service
public class MoneyWarningService {

  private static final Logger log = LoggerFactory.getLogger(MoneyWarningService.class);

  private final ModelGatewayClient modelGatewayClient;
  private final NotifyService notifyService;

  public MoneyWarningService(ModelGatewayClient modelGatewayClient, NotifyService notifyService) {
    this.modelGatewayClient = modelGatewayClient;
    this.notifyService = notifyService;
  }

  @Scheduled(initialDelay = 30, fixedDelay = 30, timeUnit = TimeUnit.SECONDS)
  public void warn() {
    try {
      modelGatewayClient
          .takeMoneyWarnings()
          .forEach(warning ->
              notifyService.notifyRole(warning.tenantId(), Roles.ADMIN, noticeFor(warning)));
    } catch (RuntimeException failure) {
      log.warn("The warnings about money could not be fetched", failure);
    }
  }

  static Notice noticeFor(MoneyWarning warning) {
    String spent = warning.spent().setScale(2, RoundingMode.HALF_UP).toPlainString();
    String numbers =
        "%s of %s %s are spent this month."
            .formatted(spent, warning.perMonth().toPlainString(), warning.currency());
    return warning.level() == MoneyLevel.REACHED
        ? new Notice(
            "Your agents have stopped: the spending limit is reached",
            numbers + " Agents answer again when you raise the limit, or next month.",
            "/admin")
        : new Notice(
            "Your spending limit is close",
            numbers + " At the limit, all agents stop. You can raise it now.",
            "/admin");
  }
}
