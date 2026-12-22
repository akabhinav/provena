package com.provena.platform.storage;

/** Points at content in object storage. Runs carry these, so their history stays small. */
public record ContentRef(String key, long size, boolean isOutsideText) {}
