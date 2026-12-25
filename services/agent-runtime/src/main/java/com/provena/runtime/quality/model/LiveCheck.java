package com.provena.runtime.quality.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * How the judge looks at real runs of an agent.
 *
 * @param share how many of 100 runs are measured
 * @param alertBelow people are told when a metric falls below it, from 0 to 1
 */
public record LiveCheck(
    @Min(0) @Max(100) int share, @DecimalMin("0") @DecimalMax("1") @Nullable Double alertBelow) {

  /** Every measured run costs a call of a model, so a company turns this on by itself. */
  public static final LiveCheck OFF = new LiveCheck(0, null);

  private static final int ALL = 100;

  /** The same run always gets the same answer, so a repeated step does not change it. */
  public boolean takes(UUID runId) {
    return Math.floorMod(runId.hashCode(), ALL) < share;
  }
}
