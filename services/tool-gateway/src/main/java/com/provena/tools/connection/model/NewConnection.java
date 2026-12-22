package com.provena.tools.connection.model;

import com.provena.tools.connection.model.Connection.Login;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/** What an admin enters to connect an app. */
public record NewConnection(
    @NotBlank @jakarta.validation.constraints.Pattern(regexp = "[a-z][a-z0-9_]{1,30}") String name,
    @NotNull Connection.Kind kind,
    @NotNull String address,
    Connection.@NotNull Login login,
    @Nullable String secret) {}
