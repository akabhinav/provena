package com.provena.tools.call.model;

import com.provena.spec.RunMode;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Everything the policy may look at. The model's own words are not among them. */
public record PolicyFacts(
    ToolGrant grant,
    ToolRisk risk,
    @Nullable String requiredRole,
    RunMode mode,
    Map<String, Object> arguments,
    Map<String, Object> records,
    Set<String> userRoles,
    boolean isForUser,
    boolean hasReadOutsideText) {}
