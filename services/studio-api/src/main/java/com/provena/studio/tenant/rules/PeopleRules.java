package com.provena.studio.tenant.rules;

import com.provena.platform.error.ConflictException;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.Roles;
import com.provena.studio.tenant.model.ChangePerson;
import com.provena.studio.tenant.model.Colleague;
import com.provena.studio.tenant.model.SignInUser;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Who may be given which role. */
public final class PeopleRules {

  /** The roles that an admin gives. Others belong to the sign-in server and stay as they are. */
  public static final List<String> GIVEN_HERE = List.of(Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);

  private PeopleRules() {}

  public static void requireGivable(List<String> roles) {
    for (String role : roles) {
      if (!GIVEN_HERE.contains(role)) {
        throw new InvalidRequestException("The role " + role + " cannot be given here");
      }
    }
  }

  /** So a company always keeps an admin: nobody can take this role away from themselves. */
  public static void requireAdminStays(Caller caller, UUID userId, ChangePerson change) {
    boolean isSelf = caller.userId().equals(userId.toString());
    if (isSelf && !(change.isActive() && change.roles().contains(Roles.ADMIN))) {
      throw new ConflictException(
          "last_admin", "You cannot take this from yourself. Another admin can do it");
    }
  }

  public static Colleague toColleague(SignInUser user, List<String> roles) {
    String name =
        Stream.of(user.firstName(), user.lastName())
            .filter(part -> part != null && !part.isBlank())
            .collect(Collectors.joining(" "));
    List<String> actions = user.requiredActions() == null ? List.of() : user.requiredActions();
    return new Colleague(
        user.id(),
        name.isBlank() ? user.username() : name,
        user.email() == null ? "" : user.email(),
        roles.stream().filter(role -> !isInternal(role)).sorted().toList(),
        user.enabled(),
        !actions.contains(SignInUser.CHOOSE_PASSWORD));
  }

  /** Those of the wanted roles that are not there yet. */
  public static List<String> missingIn(List<String> roles, List<String> wanted) {
    return wanted.stream()
        .filter(GIVEN_HERE::contains)
        .filter(role -> !roles.contains(role))
        .toList();
  }

  private static boolean isInternal(String role) {
    return role.startsWith("default-roles-")
        || List.of("offline_access", "uma_authorization").contains(role);
  }
}
