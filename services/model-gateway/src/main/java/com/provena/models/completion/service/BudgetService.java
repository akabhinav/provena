package com.provena.models.completion.service;

import com.provena.contract.completion.Payer;
import com.provena.models.completion.model.BudgetLine;
import com.provena.models.completion.model.ModelSettings.TokenLimits;
import com.provena.models.completion.repository.BudgetRepository;
import com.provena.models.completion.repository.UsageRepository;
import com.provena.models.completion.rules.BudgetRules;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Reserves tokens before a call and settles the real number afterwards. */
@Service
public class BudgetService {

  private final BudgetRepository budgetRepository;
  private final UsageRepository usageRepository;
  private final TokenLimitService tokenLimitService;
  private final Clock clock = Clock.systemUTC();

  public BudgetService(
      BudgetRepository budgetRepository,
      UsageRepository usageRepository,
      TokenLimitService tokenLimitService) {
    this.budgetRepository = budgetRepository;
    this.usageRepository = usageRepository;
    this.tokenLimitService = tokenLimitService;
  }

  /** Reserves tokens, or says which budget is full. */
  public Reservation reserve(UUID tenantId, Payer payer, BudgetLine providerLine, long tokens) {
    TokenLimits limits = tokenLimitService.limitsOf(tenantId);
    List<BudgetLine> lines =
        new ArrayList<>(BudgetRules.linesFor(tenantId, payer, limits, clock.instant()));
    lines.add(providerLine);
    lines.stream()
        .filter(budgetRepository::isMissing)
        .forEach(line -> refill(tenantId, payer, line));
    Optional<BudgetLine> full = budgetRepository.reserve(lines, tokens);
    return new Reservation(lines, tokens, full.map(BudgetLine::kind).orElse(null));
  }

  public void settle(Reservation reservation, long usedTokens) {
    budgetRepository.settle(reservation.lines(), reservation.tokens(), usedTokens);
  }

  /** After Valkey restarts, the daily totals come back from Postgres. */
  private void refill(UUID tenantId, Payer payer, BudgetLine line) {
    switch (line.kind()) {
      case TENANT_DAY ->
          budgetRepository.startWith(line, usageRepository.tokensToday(tenantId, null));
      case AGENT_DAY ->
          budgetRepository.startWith(line, usageRepository.tokensToday(tenantId, payer.agentId()));
      case RUN, TENANT_MINUTE, PROVIDER_MINUTE -> {
        // These last a minute or two, so starting again from zero does no harm.
      }
    }
  }

  /** Tokens held for one call. "Full" names the budget that had no room. */
  public record Reservation(List<BudgetLine> lines, long tokens, BudgetLine.@Nullable Kind full) {}
}
