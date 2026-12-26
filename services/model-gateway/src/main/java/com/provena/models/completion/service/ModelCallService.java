package com.provena.models.completion.service;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Usage;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.BudgetLine;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.repository.UsageRepository;
import com.provena.models.completion.rules.BudgetRules;
import com.provena.models.completion.rules.ModelRules;
import com.provena.models.completion.rules.PriceRules;
import com.provena.models.completion.rules.TokenRules;
import com.provena.models.completion.service.BudgetService.Reservation;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.TryAgainLaterException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Answers a question with the first healthy, tested model that fits the budget. */
@Service
public class ModelCallService {

  private static final int WAIT_FOR_PROVIDER = 15;

  private final ModelSettings settings;
  private final BudgetService budgetService;
  private final MoneyLimitService moneyLimitService;
  private final AskProviderService askProviderService;
  private final UsageRepository usageRepository;
  private final Clock clock = Clock.systemUTC();

  public ModelCallService(
      ModelSettings settings,
      BudgetService budgetService,
      MoneyLimitService moneyLimitService,
      AskProviderService askProviderService,
      UsageRepository usageRepository) {
    this.settings = settings;
    this.budgetService = budgetService;
    this.moneyLimitService = moneyLimitService;
    this.askProviderService = askProviderService;
    this.usageRepository = usageRepository;
  }

  public CompletionResponse complete(UUID tenantId, CompletionRequest request) {
    return complete(tenantId, request, AnswerListener.NOBODY);
  }

  public CompletionResponse complete(
      UUID tenantId, CompletionRequest request, AnswerListener listener) {
    moneyLimitService.stopIfReached(tenantId);
    BudgetLine.Kind lastFull = null;
    for (CatalogModel model : healthyModels(tenantId, request)) {
      Reservation reservation = reserve(tenantId, model, request);
      if (reservation.full() != null) {
        lastFull = reservation.full();
        stopIfSpent(lastFull);
        continue;
      }
      Optional<ModelAnswer> answer =
          askOrRelease(new PaidCall(tenantId, request, model, reservation), listener);
      if (answer.isPresent()) {
        return settle(new PaidCall(tenantId, request, model, reservation), answer.get());
      }
    }
    if (lastFull != null) {
      int seconds = BudgetRules.secondsToNextMinute(clock.instant());
      throw new TryAgainLaterException(BudgetRules.explain(lastFull), seconds);
    }
    throw new TryAgainLaterException("No tested model is available right now", WAIT_FOR_PROVIDER);
  }

  private List<CatalogModel> healthyModels(UUID tenantId, CompletionRequest request) {
    boolean isLive = request.purpose() == CompletionRequest.Purpose.LIVE;
    Set<String> tested =
        isLive ? usageRepository.findTestedModels(tenantId, request.payer()) : Set.of();
    List<CatalogModel> models = isLive ? settings.usableModels() : settings.modelsForNewWork();
    return ModelRules.candidates(request, models, tested).stream()
        .filter(askProviderService::isHealthy)
        .toList();
  }

  private Reservation reserve(UUID tenantId, CatalogModel model, CompletionRequest request) {
    long tokensPerMinute = settings.providers().get(model.provider()).tokensPerMinute();
    BudgetLine provider =
        BudgetRules.providerLine(model.provider(), tokensPerMinute, clock.instant());
    return budgetService.reserve(tenantId, request.payer(), provider, TokenRules.estimate(request));
  }

  private void stopIfSpent(BudgetLine.Kind full) {
    if (!BudgetRules.clearsSoon(full)) {
      throw new BudgetUsedUpException(BudgetRules.explain(full));
    }
  }

  private Optional<ModelAnswer> askOrRelease(PaidCall call, AnswerListener listener) {
    Optional<ModelAnswer> answer = Optional.empty();
    try {
      answer = askProviderService.ask(call.model(), call.request(), listener);
    } finally {
      if (answer.isEmpty()) {
        budgetService.settle(call.reservation(), 0);
      }
    }
    return answer;
  }

  /** A provider that hides its usage is counted with our own estimate, never as free. */
  private static ModelAnswer withUsage(PaidCall call, ModelAnswer answer) {
    return answer.inputTokens() + answer.outputTokens() > 0
        ? answer
        : answer.withUsage(
            TokenRules.estimate(call.request()) - call.request().maxOutputTokens(),
            TokenRules.estimate(answer.text()));
  }

  private CompletionResponse settle(PaidCall call, ModelAnswer given) {
    ModelAnswer answer = withUsage(call, given);
    CompletionRequest request = call.request();
    BigDecimal rate = settings.exchangeRates().get(request.currency());
    if (rate == null) {
      throw new InvalidRequestException("There is no exchange rate for " + request.currency());
    }
    BigDecimal cost = PriceRules.cost(call.model(), answer, rate);
    Usage usage = new Usage(answer.inputTokens(), answer.outputTokens(), cost, request.currency());
    budgetService.settle(call.reservation(), usage.totalTokens());
    usageRepository.save(call.tenantId(), request.payer(), call.model(), usage);
    if (request.purpose() == CompletionRequest.Purpose.TEST) {
      usageRepository.saveTestedModel(call.tenantId(), request.payer(), call.model().id());
    }
    return new CompletionResponse(
        answer.text(), answer.toolRequests(), answer.stop(), call.model().id(), usage);
  }

  private record PaidCall(
      UUID tenantId, CompletionRequest request, CatalogModel model, Reservation reservation) {}
}
