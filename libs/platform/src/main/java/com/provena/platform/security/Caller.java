package com.provena.platform.security;

import java.util.Set;
import java.util.UUID;

/**
 * Who is asking, and for which company. It comes from a signed token, never from a request body.
 */
public record Caller(UUID tenantId, String userId, String name, Set<String> roles) {

  public Caller {
    roles = roles == null ? Set.of() : Set.copyOf(roles);
  }

  public boolean hasRole(String role) {
    return roles.contains(role);
  }

  /** A platform service that acts for a tenant, with no person behind it. */
  public static Caller service(UUID tenantId, String serviceName) {
    return new Caller(tenantId, "service:" + serviceName, serviceName, Set.of());
  }
}
