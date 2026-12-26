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
    byte @Nullable [] lockedSecret,
    boolean needsSignIn) {

  public Connection(
      UUID connectionId,
      String name,
      Kind kind,
      String address,
      Login login,
      byte @Nullable [] lockedSecret) {
    this(connectionId, name, kind, address, login, lockedSecret, false);
  }

  /** The same app after its rights changed. */
  public Connection with(byte[] secret, boolean mustSignInAgain) {
    return new Connection(connectionId, name, kind, address, login, secret, mustSignInAgain);
  }

  public ConnectionView view() {
    boolean isSignedIn = login.method() == Login.Method.SIGN_IN;
    return new ConnectionView(connectionId, name, kind, address, isSignedIn, needsSignIn);
  }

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
      @Nullable String clientId,
      @Nullable SignInPlace place) {

    /** For all ways in which no person signs in. */
    public Login(
        Method method,
        @Nullable String header,
        @Nullable String tokenUrl,
        @Nullable String clientId) {
      this(method, header, tokenUrl, clientId, null);
    }

    /** The ways to sign in that we support. */
    public enum Method {
      NONE,
      API_KEY,
      BEARER,
      OAUTH_CLIENT,
      SIGN_IN
    }
  }
}
