package com.provena.studio.tenant.model;

import java.util.Set;

/** Who is signed in, and what they may do. */
public record Me(String userId, String name, String company, Set<String> roles) {}
