package com.provena.runtime.run.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** How one agent did on one day. */
public record AgentStats(
    UUID agentId,
    String agentName,
    LocalDate day,
    int runs,
    int finished,
    int failed,
    BigDecimal cost,
    String currency,
    double seconds) {}
