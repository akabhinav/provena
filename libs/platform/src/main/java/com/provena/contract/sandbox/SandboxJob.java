package com.provena.contract.sandbox;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.provena.spec.SandboxNeeds;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Work for one isolated sandbox. It is deleted when the work ends. */
public record SandboxJob(
    @NotBlank String jobId,
    @NotNull Kind kind,
    Map<String, Object> input,
    SandboxNeeds needs,
    @Nullable String token) {

  /** What runs inside the sandbox. */
  public enum Kind {
    @JsonProperty("code")
    CODE,
    @JsonProperty("browser")
    BROWSER,
    @JsonProperty("custom")
    CUSTOM
  }
}
