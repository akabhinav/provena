package com.provena.studio.tenant.model;

import java.util.List;
import java.util.UUID;

/** Someone with an account in the company, and what that person may do. */
public record Colleague(
    UUID userId,
    String name,
    String email,
    List<String> roles,
    boolean isActive,
    boolean hasChosenPassword) {}
