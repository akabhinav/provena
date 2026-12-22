package com.provena.runtime.run.workflow;

import io.temporal.failure.ApplicationFailure;

/** Finds the plain reason inside a Temporal failure. */
final class FailureText {

  private FailureText() {}

  static String explain(Throwable failure) {
    Throwable cause = failure;
    while (cause != null) {
      if (cause instanceof ApplicationFailure known) {
        return known.getOriginalMessage();
      }
      cause = cause.getCause();
    }
    return "A step took too long, even after several tries";
  }
}
