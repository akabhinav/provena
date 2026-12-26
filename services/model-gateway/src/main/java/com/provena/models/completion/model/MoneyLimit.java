package com.provena.models.completion.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/** The most to spend on models in a month, and the share in percent at which people are warned. */
public record MoneyLimit(
    @NotNull @Positive BigDecimal perMonth,
    @NotBlank String currency,
    @Min(1) @Max(99) int warnAt) {}
