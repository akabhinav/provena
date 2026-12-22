package com.provena.tools.call.client;

import com.provena.platform.error.PlatformException;
import org.springframework.http.HttpStatus;

/** The app did not answer. The action may or may not have happened. */
public class OutcomeUnknownException extends PlatformException {
  public OutcomeUnknownException(String app) {
    super(
        HttpStatus.SERVICE_UNAVAILABLE,
        "outcome_unknown",
        app + " did not answer, so it is not known whether this happened");
  }
}
