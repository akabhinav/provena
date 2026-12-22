package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** This cannot be done right now, but a later try may work. */
public class TryAgainLaterException extends PlatformException {

  private final int afterSeconds;

  public TryAgainLaterException(String message, int afterSeconds) {
    super(HttpStatus.SERVICE_UNAVAILABLE, "try_again_later", message);
    this.afterSeconds = afterSeconds;
  }

  public int afterSeconds() {
    return afterSeconds;
  }
}
