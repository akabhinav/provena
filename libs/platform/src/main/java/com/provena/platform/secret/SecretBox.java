package com.provena.platform.secret;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Locks and unlocks secrets, so the database never holds a readable password. */
@Component
@ConditionalOnProperty("provena.secrets.master-key")
public class SecretBox {

  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;
  private static final int KEY_BYTES = 32;

  private final SecretKeySpec key;
  private final SecureRandom random = new SecureRandom();

  public SecretBox(@Value("${provena.secrets.master-key}") String masterKey) {
    byte[] bytes = Base64.getDecoder().decode(masterKey);
    if (bytes.length != KEY_BYTES) {
      throw new IllegalArgumentException("SECRETS_MASTER_KEY must be 32 bytes in base64");
    }
    this.key = new SecretKeySpec(bytes, "AES");
  }

  /** The owner is part of the lock: a secret copied to another tenant's row will not open. */
  public byte[] lock(String owner, byte[] secret) {
    byte[] nonce = new byte[NONCE_BYTES];
    random.nextBytes(nonce);
    byte[] locked = run(Cipher.ENCRYPT_MODE, owner, nonce, secret);
    return ByteBuffer.allocate(NONCE_BYTES + locked.length).put(nonce).put(locked).array();
  }

  public byte[] unlock(String owner, byte[] box) {
    byte[] nonce = Arrays.copyOf(box, NONCE_BYTES);
    return run(Cipher.DECRYPT_MODE, owner, nonce, Arrays.copyOfRange(box, NONCE_BYTES, box.length));
  }

  public byte[] lockText(UUID tenantId, String secret) {
    return lock(tenantId.toString(), secret.getBytes(StandardCharsets.UTF_8));
  }

  public String unlockText(UUID tenantId, byte[] box) {
    return new String(unlock(tenantId.toString(), box), StandardCharsets.UTF_8);
  }

  private byte[] run(int mode, String owner, byte[] nonce, byte[] input) {
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
      cipher.updateAAD(owner.getBytes(StandardCharsets.UTF_8));
      return cipher.doFinal(input);
    } catch (GeneralSecurityException error) {
      throw new IllegalStateException("A secret could not be opened", error);
    }
  }
}
