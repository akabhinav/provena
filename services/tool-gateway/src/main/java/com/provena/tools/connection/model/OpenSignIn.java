package com.provena.tools.connection.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A sign-in that has begun. The "proof" shows that the one who comes back is the one who left.
 * Without "connectionId" it is for a new app.
 */
public record OpenSignIn(
    NewSignIn wanted,
    SignInPlace place,
    @Nullable String clientSecret,
    String proof,
    @Nullable UUID connectionId) {}
