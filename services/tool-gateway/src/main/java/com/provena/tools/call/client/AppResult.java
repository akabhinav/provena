package com.provena.tools.call.client;

import org.jspecify.annotations.Nullable;

/** A clear answer from an app: it happened, or the app refused. */
public record AppResult(boolean isDone, @Nullable Object data, @Nullable String problem) {

  public static AppResult done(@Nullable Object data) {
    return new AppResult(true, data, null);
  }

  public static AppResult refused(String problem) {
    return new AppResult(false, null, problem);
  }
}
