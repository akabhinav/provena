package com.provena.contract.completion;

import java.math.BigDecimal;
import java.util.UUID;

/** Something that the admins of a company should hear once in a month. */
public record MoneyWarning(
    UUID tenantId, MoneyLevel level, BigDecimal spent, BigDecimal perMonth, String currency) {}
