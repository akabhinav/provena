package com.provena.platform.security;

/** The roles that the platform itself understands. Tenants may add their own approver roles. */
public final class Roles {
  public static final String BUILDER = "builder";
  public static final String MANAGER = "manager";
  public static final String ADMIN = "admin";

  private Roles() {}
}
