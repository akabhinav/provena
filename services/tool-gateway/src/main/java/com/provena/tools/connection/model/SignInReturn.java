package com.provena.tools.connection.model;

import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/** What the app adds to the address when it sends the person back to us. */
public record SignInReturn(
    @NotBlank String state, @Nullable String code, @Nullable String iss, @Nullable String error) {}
