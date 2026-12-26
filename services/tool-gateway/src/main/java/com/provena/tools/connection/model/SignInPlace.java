package com.provena.tools.connection.model;

import org.jspecify.annotations.Nullable;

/**
 * Where a person signs in to an app, and who we are there. The "issuer" is the name of the sign-in
 * server. With "namesIssuer" the server promises to say its name when the person comes back.
 */
public record SignInPlace(
    String signInUrl,
    String tokenUrl,
    String clientId,
    @Nullable String scope,
    @Nullable String resource,
    @Nullable String issuer,
    boolean namesIssuer) {}
