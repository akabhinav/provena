package com.provena.tools.call.client;

import org.jspecify.annotations.Nullable;

/** What an app knows about an earlier try. */
public record AppLookup(Answer answer, @Nullable AppResult result) {

  /** Only NEVER_HAPPENED makes it safe to send again. */
  public enum Answer {
    FOUND,
    NEVER_HAPPENED,
    CANNOT_TELL
  }

  public static AppLookup of(Answer answer) {
    return new AppLookup(answer, null);
  }
}
