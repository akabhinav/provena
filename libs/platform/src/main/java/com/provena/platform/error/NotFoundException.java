package com.provena.platform.error;

import org.springframework.http.HttpStatus;

/** The thing does not exist, or belongs to another tenant. We never say which. */
public class NotFoundException extends PlatformException {
  public NotFoundException(String what) {
    super(HttpStatus.NOT_FOUND, "not_found", what + " was not found");
  }
}
