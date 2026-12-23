package com.provena.tools.connection.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A business app that a company has connected. The secret is locked until the moment of use. */
public record Connection(
    UUID connectionId,
    String name,
    Kind kind,
    String address,
    Login login,
    byte @Nullable [] lockedSecret) {

  /** How we talk to the app. */
  public enum Kind {
    REST,
    MCP,
    A2A,
    SANDBOX
  }

  /** How we sign in to the app. */
  public record Login(
      Method method,
      @Nullable String header,
      @Nullable String tokenUrl,
      @Nullable String clientId) {

    /** The ways to sign in that we support. */
    public enum Method {
      NONE,
      API_KEY,
      BEARER,
      OAUTH_CLIENT
    }
  }
}
