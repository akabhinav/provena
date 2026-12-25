package com.provena.runtime.trial.model;

import com.provena.runtime.run.model.RunSummary;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What people did in one old case, next to what the agent would have done. */
public record TrialCaseView(
    RunSummary run,
    String input,
    String peopleDid,
    @Nullable String agentSaid,
    List<TrialAction> actions,
    @Nullable Verdict verdict,
    @Nullable String reason,
    @Nullable String decidedBy) {}
