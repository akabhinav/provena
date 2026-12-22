package com.provena.contract.completion;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** One message in a conversation with a model. */
public record ChatMessage(
    Role role,
    @Nullable String text,
    List<ToolRequest> toolRequests,
    @Nullable String answersRequest) {

  public ChatMessage {
    toolRequests = toolRequests == null ? List.of() : toolRequests;
  }

  /** Who wrote the message. */
  public enum Role {
    @JsonProperty("system")
    SYSTEM,
    @JsonProperty("user")
    USER,
    @JsonProperty("assistant")
    ASSISTANT,
    @JsonProperty("tool")
    TOOL
  }
}
