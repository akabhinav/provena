package com.provena.contract.approval;

import org.jspecify.annotations.Nullable;

/** The answer to UseApproval. The verdict is null if the approval does not fit the action. */
public record UsedApproval(@Nullable ApprovalVerdict verdict, @Nullable String decidedBy) {}
