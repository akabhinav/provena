package com.provena.runtime.notice.model;

import java.util.UUID;

/**
 * Where the people with one role want to be told. The address is locked, because it can be a
 * secret.
 */
public record NoticeTarget(UUID targetId, String role, Kind kind, byte[] lockedAddress) {

  /** How we reach them. */
  public enum Kind {
    EMAIL,
    SLACK
  }
}
