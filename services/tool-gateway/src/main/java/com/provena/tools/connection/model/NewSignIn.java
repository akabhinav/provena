package com.provena.tools.connection.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * What an admin enters before the page of the app opens. Many MCP servers tell us everything else.
 * For the others, the company registers Provena at the app and enters what it got there.
 */
public record NewSignIn(
    @NotBlank @Pattern(regexp = "[a-z][a-z0-9_]{1,30}") String name,
    Connection.@NotNull Kind kind,
    @NotNull String address,
    @Nullable String openApi,
    @Nullable Registration registration) {

  /** How the app knows Provena. */
  public record Registration(
      @NotBlank String clientId,
      @Nullable String clientSecret,
      @Nullable String signInUrl,
      @Nullable String tokenUrl,
      @Nullable String scope) {}
}
