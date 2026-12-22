package com.provena.tools.call.model;

/** What the policy says about an action, and why. */
public record Decision(Kind kind, String reason) {

  /** The three possible decisions. */
  public enum Kind {
    ALLOW,
    ASK_PERSON,
    DENY
  }

  public static Decision allow() {
    return new Decision(Kind.ALLOW, "Within its limits");
  }

  public static Decision askPerson(String reason) {
    return new Decision(Kind.ASK_PERSON, reason);
  }

  public static Decision deny(String reason) {
    return new Decision(Kind.DENY, reason);
  }
}
