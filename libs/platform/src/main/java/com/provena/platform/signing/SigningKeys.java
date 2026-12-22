package com.provena.platform.signing;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Reads signing keys from their base64 form. */
final class SigningKeys {

  private SigningKeys() {}

  static byte[] message(String purpose, String text) {
    return (purpose + "\n" + text).getBytes(StandardCharsets.UTF_8);
  }

  static PrivateKey privateKey(String base64) {
    try {
      byte[] bytes = Base64.getDecoder().decode(base64);
      return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(bytes));
    } catch (GeneralSecurityException error) {
      throw new IllegalArgumentException("SIGNING_PRIVATE_KEY is not a valid key", error);
    }
  }

  static PublicKey publicKey(String base64) throws GeneralSecurityException {
    byte[] bytes = Base64.getDecoder().decode(base64);
    return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(bytes));
  }
}
