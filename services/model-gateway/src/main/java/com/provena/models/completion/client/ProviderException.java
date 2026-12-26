package com.provena.models.completion.client;

import org.jspecify.annotations.Nullable;

/** A provider failed. The kind says what to do about it. */
public class ProviderException extends RuntimeException {

  private final Kind kind;

  public ProviderException(Kind kind, String message, @Nullable Throwable cause) {
    super(message, cause);
    this.kind = kind;
  }

  public Kind kind() {
    return kind;
  }

  /** What a failure means for the next step. */
  public enum Kind {
    USE_ANOTHER,
    OUR_MISTAKE
  }
}
