package com.provena.runtime.live.model;

import org.jspecify.annotations.Nullable;

/** Something that just happened in a run, for people who are watching it. */
public record LiveEvent(Type type, String key, String title, String status, @Nullable String text) {

  /** What kind of news it is. */
  public enum Type {
    STATUS,
    STEP,
    APPROVAL,
    /** More of an answer that the model still writes. The status "again" throws away the rest. */
    DRAFT
  }
}
