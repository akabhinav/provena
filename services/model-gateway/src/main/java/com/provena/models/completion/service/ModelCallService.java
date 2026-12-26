package com.provena.models.completion.service;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Usage;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.BudgetLine;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelRoute;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.repository.UsageRepository;
import com.provena.models.completion.rules.BudgetRules;
import com.provena.models.completion.rules.PriceRules;
import com.provena.models.completion.rules.TokenRules;
import com.provena.models.completion.service.BudgetService.Reservation;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.TryAgainLaterException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;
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
  private final ModelRouteService modelRouteService;
  private final UsageRepository usageRepository;
  private final Clock clock = Clock.systemUTC();

  public ModelCallService(
      ModelSettings settings,
      BudgetService budgetService,
      MoneyLimitService moneyLimitService,
      AskProviderService askProviderService,
      ModelRouteService modelRouteService,
      UsageRepository usageRepository) {
    this.settings = settings;
    this.budgetService = budgetService;
    this.moneyLimitService = moneyLimitService;
    this.askProviderService = askProviderService;
    this.modelRouteService = modelRouteService;
    this.usageRepository = usageRepository;
  }

  public CompletionResponse complete(UUID tenantId, CompletionRequest request) {
    return complete(tenantId, request, AnswerListener.NOBODY);
  }

  public CompletionResponse complete(
      UUID tenantId, CompletionRequest request, AnswerListener listener) {
    moneyLimitService.stopIfReached(tenantId);
    BudgetLine.Kind lastFull = null;
    for (ModelRoute route : modelRouteService.healthyRoutes(tenantId, request)) {
      Reservation reservation = reserve(tenantId, route, request);
      if (reservation.full() != null) {
        lastFull = reservation.full();
        stopIfSpent(lastFull);
        continue;
      }
      Optional<ModelAnswer> answer =
          askOrRelease(new PaidCall(tenantId, request, route, reservation), listener);
      if (answer.isPresent()) {
        return settle(new PaidCall(tenantId, request, route, reservation), answer.get());
      }
    }
    if (lastFull != null) {
      int seconds = BudgetRules.secondsToNextMinute(clock.instant());
      throw new TryAgainLaterException(BudgetRules.explain(lastFull), seconds);
    }
    throw new TryAgainLaterException("No tested model is available right now", WAIT_FOR_PROVIDER);
  }

  private Reservation reserve(UUID tenantId, ModelRoute route, CompletionRequest request) {
    BudgetLine provider =
        BudgetRules.providerLine(route.line(), route.provider().tokensPerMinute(), clock.instant());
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
      answer = askProviderService.ask(call.route(), call.request(), listener);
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
    BigDecimal cost = PriceRules.cost(call.route().model(), answer, rate);
    Usage usage = new Usage(answer.inputTokens(), answer.outputTokens(), cost, request.currency());
    budgetService.settle(call.reservation(), usage.totalTokens());
    usageRepository.save(call.tenantId(), request.payer(), call.route().paid(), usage);
    if (request.purpose() == CompletionRequest.Purpose.TEST) {
      usageRepository.saveTestedModel(call.tenantId(), request.payer(), call.route().model().id());
    }
    return new CompletionResponse(
        answer.text(), answer.toolRequests(), answer.stop(), call.route().model().id(), usage);
  }

  private record PaidCall(
      UUID tenantId, CompletionRequest request, ModelRoute route, Reservation reservation) {}
}
