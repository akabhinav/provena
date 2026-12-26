package com.provena.models.completion.model;

import com.provena.contract.completion.MoneyLevel;
import java.math.BigDecimal;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** What was spent since the first day of the month, next to the limit. All days are in UTC. */
public record MoneyState(
    @Nullable MoneyLimit limit,
    BigDecimal spent,
    String currency,
    MoneyLevel level,
    Set<String> currencies) {}
