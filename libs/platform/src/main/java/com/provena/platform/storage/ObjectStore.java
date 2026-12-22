package com.provena.platform.storage;

import com.provena.platform.error.NotFoundException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Stores large or private content. Every key starts with its tenant. */
public interface ObjectStore {

  void put(String key, byte[] content);

  Optional<byte[]> get(String key);

  /**
   * Stores text for one tenant. The same name always gives the same key, so a retry is harmless.
   */
  default ContentRef putText(UUID tenantId, String name, String text, boolean isOutsideText) {
    byte[] content = text.getBytes(StandardCharsets.UTF_8);
    String key = tenantId + "/" + name;
    put(key, content);
    return new ContentRef(key, content.length, isOutsideText);
  }

  /** Refuses a key of another tenant, even if a caller somehow got one. */
  default String getText(UUID tenantId, ContentRef ref) {
    // Two dots would climb out of the tenant's own folder.
    if (!ref.key().startsWith(tenantId + "/") || ref.key().contains("..")) {
      throw new NotFoundException("The content");
    }
    return get(ref.key())
        .map(content -> new String(content, StandardCharsets.UTF_8))
        .orElseThrow(() -> new NotFoundException("The content"));
  }
}
