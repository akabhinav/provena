package com.provena.studio.pipeline.rules;

import com.provena.studio.pipeline.model.KeyParts;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Writes and reads keys. A key names its company, so it can be looked up without a sign-in. */
public final class KeyRules {

  private static final String START = "pvk_";
  private static final int ID_BYTES = 16;
  private static final int SECRET_BYTES = 32;
  private static final int ALL_BYTES = 2 * ID_BYTES + SECRET_BYTES;

  private KeyRules() {}

  public static String write(UUID tenantId, UUID keyId, SecureRandom chance) {
    byte[] secret = new byte[SECRET_BYTES];
    chance.nextBytes(secret);
    byte[] all =
        ByteBuffer.allocate(ALL_BYTES)
            .putLong(tenantId.getMostSignificantBits())
            .putLong(tenantId.getLeastSignificantBits())
            .putLong(keyId.getMostSignificantBits())
            .putLong(keyId.getLeastSignificantBits())
            .put(secret)
            .array();
    return START + Base64.getUrlEncoder().withoutPadding().encodeToString(all);
  }

  /** Nothing if this is not one of our keys at all. */
  public static Optional<KeyParts> read(@Nullable String header) {
    String key = header == null ? "" : header.replaceFirst("^Bearer ", "");
    if (!key.startsWith(START)) {
      return Optional.empty();
    }
    try {
      byte[] all = Base64.getUrlDecoder().decode(key.substring(START.length()));
      if (all.length != ALL_BYTES) {
        return Optional.empty();
      }
      ByteBuffer parts = ByteBuffer.wrap(all);
      UUID tenantId = new UUID(parts.getLong(), parts.getLong());
      UUID keyId = new UUID(parts.getLong(), parts.getLong());
      return Optional.of(new KeyParts(tenantId, keyId, hash(all)));
    } catch (IllegalArgumentException notBase64) {
      return Optional.empty();
    }
  }

  /** The secret is long and made by chance, so a plain hash is enough. */
  private static byte[] hash(byte[] key) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(key);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException("Every Java has SHA-256", impossible);
    }
  }
}
