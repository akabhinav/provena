package com.provena.studio.tenant.model;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** An account as the sign-in server keeps it. */
public record SignInUser(
    @Nullable UUID id,
    String username,
    @Nullable String firstName,
    @Nullable String lastName,
    @Nullable String email,
    boolean enabled,
    @Nullable Map<String, List<String>> attributes,
    @Nullable List<String> requiredActions) {

  public static final String TENANT = "tenant_id";
  public static final String CHOOSE_PASSWORD = "UPDATE_PASSWORD";

  public static SignInUser invited(UUID tenantId, InvitePerson person) {
    return new SignInUser(
        null,
        person.email(),
        person.firstName(),
        person.lastName(),
        person.email(),
        true,
        Map.of(TENANT, List.of(tenantId.toString())),
        List.of(CHOOSE_PASSWORD));
  }

  public boolean belongsTo(UUID tenantId) {
    return attributes != null && List.of(tenantId.toString()).equals(attributes.get(TENANT));
  }

  public SignInUser withEnabled(boolean isEnabled) {
    return new SignInUser(
        id, username, firstName, lastName, email, isEnabled, attributes, requiredActions);
  }
}
