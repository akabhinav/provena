package com.provena.tools.connection.model;

import java.util.UUID;

/**
 * A connection as people see it. It never includes the secret. With "isSignedIn", a person gave the
 * rights at the page of the app.
 */
public record ConnectionView(
    UUID connectionId,
    String name,
    Connection.Kind kind,
    String address,
    boolean isSignedIn,
    boolean needsSignIn) {}
