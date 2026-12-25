package com.provena.runtime.review.model;

/** Why a person should look at a run. The most urgent reason comes first. */
public enum ReviewReason {
  THUMBS_DOWN,
  LOW_SCORE,
  /** The judge liked it. A few of these show if the judge can be trusted. */
  CHECK_JUDGE
}
