package com.provena.contract.completion;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.provena.spec.ModelTier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** A question for a model. The caller names a tier, never a model. */
public record CompletionRequest(
    @NotNull Payer payer,
    @NotNull Purpose purpose,
    @NotNull ModelTier tier,
    @Nullable ModelTier fallbackTier,
    @NotEmpty List<ChatMessage> messages,
    @Nullable List<ToolOffer> tools,
    @Nullable String mustUseTool,
    @Positive int maxOutputTokens,
    @NotBlank String currency,
    int rehearsal) {

  public CompletionRequest {
    tools = tools == null ? List.of() : tools;
  }

  /** Why the model is called. It decides which models are allowed. */
  public enum Purpose {
    @JsonProperty("live")
    LIVE,
    @JsonProperty("test")
    TEST,
    @JsonProperty("studio")
    STUDIO
  }
}
