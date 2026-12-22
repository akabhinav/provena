package com.provena.platform.security;

import com.provena.platform.error.NotAllowedException;
import java.util.Arrays;

/** Decides whether a caller's role is enough. */
public final class RoleRules {

  private RoleRules() {}

  public static void requireAny(Caller caller, String... roles) {
    boolean allowed = Arrays.stream(roles).anyMatch(caller::hasRole);
    if (!allowed) {
      throw new NotAllowedException(
          "You need the role "
              + String.join(" or ", roles)
              + " for this. An admin of your company can give it to you.");
    }
  }
}
