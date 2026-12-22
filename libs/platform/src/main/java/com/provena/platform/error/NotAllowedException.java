package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** The caller may not do this. */
public class NotAllowedException extends PlatformException {
  public NotAllowedException(String message) {
    super(HttpStatus.FORBIDDEN, "not_allowed", message);
  }
}
