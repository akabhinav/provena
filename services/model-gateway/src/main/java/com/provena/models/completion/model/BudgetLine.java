package com.provena.models.completion.model;

/** One counter that a call must fit into. */
public record BudgetLine(Kind kind, String key, long limit, long lifetimeSeconds) {

  /** Which budget this is. */
  public enum Kind {
    RUN,
    AGENT_DAY,
    TENANT_DAY,
    TENANT_MINUTE,
    PROVIDER_MINUTE
  }
}
