package com.provena.models.completion.service;

import com.provena.contract.completion.MoneyLevel;
import com.provena.contract.completion.MoneyWarning;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.MoneyLimit;
import com.provena.models.completion.model.MoneyState;
import com.provena.models.completion.repository.MoneyLimitRepository;
import com.provena.models.completion.rules.MoneyRules;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Keeps what a company spends on models within the limit that its admin chose. */
@Service
public class MoneyLimitService {

  /** Adding up a month for every call would be slow, so the sum may be this old. */
  private static final Duration GOOD_FOR = Duration.ofSeconds(10);

  private final MoneyLimitRepository moneyLimitRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final ModelSettings settings;
  private final Map<UUID, Seen> seen = new ConcurrentHashMap<>();

  public MoneyLimitService(
      MoneyLimitRepository moneyLimitRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      ModelSettings settings) {
    this.moneyLimitRepository = moneyLimitRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.settings = settings;
  }

  /** The price of a call is known only afterwards, so the last calls may go a little over. */
  public void stopIfReached(UUID tenantId) {
    Seen last = seen.get(tenantId);
    if (last == null || last.at().plus(GOOD_FOR).isBefore(Instant.now())) {
      last = new Seen(Instant.now(), stateOf(tenantId).level());
      seen.put(tenantId, last);
    }
    if (last.level() == MoneyLevel.REACHED) {
      throw new BudgetUsedUpException(
          "Your company has reached its spending limit for this month. An admin can raise it.");
    }
  }

  public MoneyState stateOf(UUID tenantId) {
    return tenantSession.inTransaction(
        tenantId,
        () -> {
          Optional<MoneyLimit> limit = moneyLimitRepository.find(tenantId);
          Map<String, BigDecimal> amounts = moneyLimitRepository.spentSince(tenantId, thisMonth());
          Map<String, BigDecimal> rates = settings.exchangeRates();
          String currency = limit.map(MoneyLimit::currency).orElseGet(() -> mostUsed(amounts));
          BigDecimal spent = MoneyRules.total(amounts, currency, rates);
          return new MoneyState(
              limit.orElse(null),
              spent,
              currency,
              MoneyRules.levelOf(spent, limit.orElse(null)),
              new TreeSet<>(rates.keySet()));
        });
  }

  /** No limit means that only the token limits count. */
  public MoneyState change(Caller caller, @Nullable MoneyLimit limit) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    if (limit != null && !settings.exchangeRates().containsKey(limit.currency())) {
      throw new InvalidRequestException("There is no exchange rate for " + limit.currency());
    }
    UUID tenantId = caller.tenantId();
    tenantSession.inTransaction(
        tenantId,
        () -> {
          if (limit == null) {
            moneyLimitRepository.delete(tenantId);
          } else {
            moneyLimitRepository.save(tenantId, limit);
          }
          Map<String, Object> details = limit == null ? Map.of() : Map.of("limit", limit);
          auditRepository.add(caller, "money_limit.change", "tenant", details);
        });
    seen.remove(tenantId);
    return stateOf(tenantId);
  }

  /** The warnings that nobody has heard yet. Each one is handed out once. */
  public List<MoneyWarning> takeWarnings() {
    return moneyLimitRepository.findTenants().stream()
        .map(this::takeWarning)
        .filter(Objects::nonNull)
        .toList();
  }

  private @Nullable MoneyWarning takeWarning(UUID tenantId) {
    MoneyState state = stateOf(tenantId);
    if (state.limit() == null
        || state.level() == MoneyLevel.FINE
        || !moneyLimitRepository.isFirstTelling(tenantId, thisMonth(), state.level())) {
      return null;
    }
    return new MoneyWarning(
        tenantId, state.level(), state.spent(), state.limit().perMonth(), state.currency());
  }

  private String mostUsed(Map<String, BigDecimal> amounts) {
    return amounts.entrySet().stream()
        .max(Map.Entry.comparingByValue())
        .map(Map.Entry::getKey)
        .orElse(settings.priceCurrency());
  }

  private static LocalDate thisMonth() {
    return LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
  }

  private record Seen(Instant at, MoneyLevel level) {}
}
