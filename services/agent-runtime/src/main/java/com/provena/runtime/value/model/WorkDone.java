package com.provena.runtime.value.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What an agent did for people in some days. The work of its team is part of it.
 *
 * @param approvals how often a person had to decide something for these cases
 */
public record WorkDone(
    UUID agentId,
    String agentName,
    int cases,
    int failed,
    int approvals,
    BigDecimal modelCost,
    String currency) {}
