package com.provena.platform.storage;

/** Points at content in object storage. Runs carry these, so their history stays small. */
public record ContentRef(String key, long size, boolean isOutsideText) {

  /**
   * The same content, marked as built on text from outside, so that nobody trusts it by mistake.
   */
  public ContentRef asOutsideText() {
    return new ContentRef(key, size, true);
  }
}
