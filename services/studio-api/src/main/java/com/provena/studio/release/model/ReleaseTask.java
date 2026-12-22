package com.provena.studio.release.model;

import java.util.UUID;

/** One service that must hear about one agent. */
public record ReleaseTask(UUID tenantId, UUID agentId, Target target, long change) {

  /** The two services that keep a copy of each release. */
  public enum Target {
    RUNTIME,
    TOOLS
  }
}
