package com.provena.release.model;

import com.provena.platform.signing.SignedText;
import org.jspecify.annotations.Nullable;

/** Sent by the studio to the run side. A deployment is present only when something goes live. */
public record ReleaseMessage(SignedText bundle, String purpose, @Nullable Deployment deployment) {

  public static final String TEST = "test";
  public static final String LIVE = "live";
}
