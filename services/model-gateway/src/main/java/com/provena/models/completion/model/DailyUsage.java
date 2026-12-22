package com.provena.models.completion.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Tokens and cost of one model on one day. */
public record DailyUsage(
    LocalDate day, String model, long calls, long tokens, BigDecimal cost, String currency) {}
