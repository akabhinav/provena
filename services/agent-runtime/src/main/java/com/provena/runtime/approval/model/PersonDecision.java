package com.provena.runtime.approval.model;

import com.provena.contract.approval.ApprovalVerdict;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What a person decided about one action. */
public record PersonDecision(
    UUID approvalId,
    ApprovalVerdict verdict,
    @Nullable Map<String, Object> editedArguments,
    @Nullable String comment) {}
