package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** The request was fine, but the current state does not allow it. */
public class ConflictException extends PlatformException {
  public ConflictException(String code, String message) {
    super(HttpStatus.CONFLICT, code, message);
  }
}
