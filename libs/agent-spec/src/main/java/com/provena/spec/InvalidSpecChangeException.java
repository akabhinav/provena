package com.provena.spec;

/** A proposed edit does not fit the spec it was made for. */
public class InvalidSpecChangeException extends RuntimeException {
  public InvalidSpecChangeException(String message) {
    super(message);
  }
}
