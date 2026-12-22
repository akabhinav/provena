package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What an isolated agent needs from its sandbox. */
public record SandboxNeeds(
    @Nullable String image,
    @JsonProperty("allowed_sites") List<String> allowedSites,
    Integer seconds,
    @JsonProperty("memory_mb") Integer memoryMb) {

  private static final int STANDARD_SECONDS = 60;
  private static final int STANDARD_MEMORY_MB = 512;

  public SandboxNeeds {
    allowedSites = allowedSites == null ? List.of() : List.copyOf(allowedSites);
    seconds = seconds == null ? STANDARD_SECONDS : seconds;
    memoryMb = memoryMb == null ? STANDARD_MEMORY_MB : memoryMb;
  }
}
