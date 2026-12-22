package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** A value in the request is missing or wrong. */
public class InvalidRequestException extends PlatformException {
  public InvalidRequestException(String message) {
    super(HttpStatus.BAD_REQUEST, "invalid_request", message);
  }
}
