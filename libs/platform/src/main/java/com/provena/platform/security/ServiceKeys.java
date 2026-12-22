package com.provena.platform.security;

import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Reads the keys with which our services sign their calls to each other. */
final class ServiceKeys {

  private ServiceKeys() {}

  static ECPrivateKey privateKey(String base64) {
    try {
      return (ECPrivateKey)
          KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(decode(base64)));
    } catch (GeneralSecurityException error) {
      throw new IllegalArgumentException("INTERNAL_PRIVATE_KEY is not a valid key", error);
    }
  }

  /**
   * Keeps only the keys of the callers, so that no other service can get in. The text holds a name,
   * "=" and a key for each service, with commas in between. A name may stand there twice while its
   * key is being changed.
   */
  static JWKSet publicKeys(String text, List<String> callers) {
    List<JWK> keys = new ArrayList<>();
    for (String entry : text.split(",")) {
      String[] nameAndKey = entry.strip().split("=", 2);
      if (nameAndKey.length == 2 && callers.contains(nameAndKey[0])) {
        keys.add(publicKey(nameAndKey[0], nameAndKey[1]));
      }
    }
    for (String caller : callers) {
      if (keys.stream().noneMatch(key -> caller.equals(key.getKeyID()))) {
        throw new IllegalArgumentException("INTERNAL_PUBLIC_KEYS has no key of " + caller);
      }
    }
    return new JWKSet(keys);
  }

  private static JWK publicKey(String name, String base64) {
    try {
      ECPublicKey key =
          (ECPublicKey)
              KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(decode(base64)));
      return new ECKey.Builder(Curve.P_256, key).keyID(name).build();
    } catch (GeneralSecurityException error) {
      throw new IllegalArgumentException("The public key of " + name + " is not valid", error);
    }
  }

  private static byte[] decode(String base64) {
    return Base64.getDecoder().decode(base64);
  }
}
