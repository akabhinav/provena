package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** An error with a message that is safe to show to a person. */
public abstract class PlatformException extends RuntimeException {

  private final HttpStatus status;
  private final String code;

  protected PlatformException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public HttpStatus status() {
    return status;
  }

  public String code() {
    return code;
  }
}
