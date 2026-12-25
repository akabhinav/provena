package com.provena.runtime.value.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/** What people of the company say about the same work without the agent. */
public record WorkByHand(
    @NotNull @DecimalMin("0.1") @DecimalMax("10000") @Digits(integer = 5, fraction = 1)
        BigDecimal minutesPerCase,
    @NotNull @DecimalMin("0") @DecimalMax("10000") @Digits(integer = 5, fraction = 1)
        BigDecimal minutesPerApproval,
    @NotNull @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2)
        BigDecimal costPerHour,
    @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {}
