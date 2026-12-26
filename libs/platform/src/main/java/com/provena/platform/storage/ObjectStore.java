package com.provena.platform.storage;

import com.provena.platform.error.NotFoundException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Stores large or private content. Every key starts with its tenant. */
public interface ObjectStore {

  void put(String key, byte[] content);

  Optional<byte[]> get(String key);

  /** Deletes everything whose key starts like this. Nothing there is fine too. */
  void deleteAll(String start);

  /** Deletes one folder of a tenant. The name must end with a slash, so no other folder is hit. */
  default void deleteAll(UUID tenantId, String folder) {
    if (folder.length() < 2 || !folder.endsWith("/") || folder.contains("..")) {
      throw new IllegalArgumentException("This is not a folder: " + folder);
    }
    deleteAll(tenantId + "/" + folder);
  }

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
