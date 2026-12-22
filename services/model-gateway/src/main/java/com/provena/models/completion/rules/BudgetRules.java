package com.provena.models.completion.rules;

import com.provena.contract.completion.Payer;
import com.provena.models.completion.model.BudgetLine;
import com.provena.models.completion.model.ModelSettings.TokenLimits;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Decides what a full budget means: wait a little, or stop. */
public final class BudgetRules {

  private static final long DAY = Duration.ofHours(48).toSeconds();
  private static final long MINUTE = Duration.ofMinutes(2).toSeconds();

  private BudgetRules() {}

  /** The budgets that one call must fit into. The narrowest comes first. */
  public static List<BudgetLine> linesFor(
      UUID tenantId, Payer payer, TokenLimits limits, Instant now) {
    List<BudgetLine> lines = new ArrayList<>();
    LocalDate day = LocalDate.ofInstant(now, ZoneOffset.UTC);
    if (payer.runId() != null && payer.runTokensLeft() != null) {
      // The runtime keeps the total of a run. This line only stops parallel calls from sharing it
      // twice. Code in a sandbox names its whole budget, so there we keep the total ourselves.
      long seconds = payer.wholeRunSeconds() == null ? MINUTE : payer.wholeRunSeconds();
      lines.add(line(BudgetLine.Kind.RUN, "run:" + payer.runId(), payer.runTokensLeft(), seconds));
    }
    if (payer.agentId() != null) {
      String key = "agent:" + payer.agentId() + ":" + day;
      lines.add(line(BudgetLine.Kind.AGENT_DAY, key, limits.agentTokensPerDay(), DAY));
    }
    lines.add(
        line(
            BudgetLine.Kind.TENANT_DAY,
            "tenant:" + tenantId + ":" + day,
            limits.tenantTokensPerDay(),
            DAY));
    lines.add(
        line(
            BudgetLine.Kind.TENANT_MINUTE,
            "tenant:" + tenantId + ":m" + minuteOf(now),
            limits.tenantTokensPerMinute(),
            MINUTE));
    return lines;
  }

  public static BudgetLine providerLine(String provider, long tokensPerMinute, Instant now) {
    String key = "provider:" + provider + ":m" + minuteOf(now);
    return line(BudgetLine.Kind.PROVIDER_MINUTE, key, tokensPerMinute, MINUTE);
  }

  /** A per-minute budget clears by itself. A total does not. */
  public static boolean clearsSoon(BudgetLine.Kind full) {
    return full == BudgetLine.Kind.TENANT_MINUTE || full == BudgetLine.Kind.PROVIDER_MINUTE;
  }

  public static int secondsToNextMinute(Instant now) {
    return (int) (60 - now.getEpochSecond() % 60);
  }

  public static String explain(BudgetLine.Kind full) {
    return switch (full) {
      case RUN -> "This run has used its token budget";
      case AGENT_DAY -> "This agent has used its tokens for today";
      case TENANT_DAY ->
          "Your company has used its tokens for today. An admin can raise the limit.";
      case TENANT_MINUTE, PROVIDER_MINUTE -> "Too many tokens this minute";
    };
  }

  private static BudgetLine line(BudgetLine.Kind kind, String key, long limit, long seconds) {
    return new BudgetLine(kind, "budget:" + key, limit, seconds);
  }

  private static long minuteOf(Instant now) {
    return now.getEpochSecond() / 60;
  }
}
