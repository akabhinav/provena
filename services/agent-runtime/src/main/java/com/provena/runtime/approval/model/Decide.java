package com.provena.runtime.approval.model;

import com.provena.contract.approval.ApprovalVerdict;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** A person's answer to a card. */
public record Decide(
    @NotNull ApprovalVerdict verdict,
    @Nullable Map<String, Object> editedArguments,
    @Nullable @Size(max = 2000) String comment) {}
