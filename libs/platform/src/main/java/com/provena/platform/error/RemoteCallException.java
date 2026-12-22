package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** Another Provena service refused or failed a call. */
public class RemoteCallException extends PlatformException {

  private final int afterSeconds;

  public RemoteCallException(HttpStatus status, String code, String message, int afterSeconds) {
    super(status, code, message);
    this.afterSeconds = afterSeconds;
  }

  public int afterSeconds() {
    return afterSeconds;
  }

  /** True when the same request could succeed later without any change. */
  public boolean isTemporary() {
    return status().is5xxServerError() || status() == HttpStatus.TOO_MANY_REQUESTS;
  }
}
