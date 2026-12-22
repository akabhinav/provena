package com.provena.platform.security;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Makes a key pair for each of three services, and the settings that they would have. */
final class TestKeys {

  private final Map<String, KeyPair> pairs =
      Stream.of("agent-runtime", "studio-api", "sandbox-manager")
          .collect(Collectors.toMap(name -> name, name -> newPair()));

  /** The tokens of one service, which accepts calls only from the callers. */
  InternalTokens tokensOf(String service, String... callers) {
    KeyPair own = pairs.get(service);
    return tokensWith(own == null ? "" : text(own.getPrivate().getEncoded()), service, callers);
  }

  /** A service that uses the name of another service, but has only its own key. */
  InternalTokens pretender(String realName, String usedName) {
    return tokensWith(text(pairs.get(realName).getPrivate().getEncoded()), usedName);
  }

  String publicKeys() {
    return pairs.entrySet().stream()
        .map(pair -> pair.getKey() + "=" + text(pair.getValue().getPublic().getEncoded()))
        .collect(Collectors.joining(","));
  }

  private InternalTokens tokensWith(String privateKey, String service, String... callers) {
    return new InternalTokens(
        new AuthSettings("http://issuer", "http://issuer/certs", "provena", service),
        new InternalSettings(privateKey, publicKeys(), List.of(callers)));
  }

  private static String text(byte[] key) {
    return Base64.getEncoder().encodeToString(key);
  }

  private static KeyPair newPair() {
    try {
      KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec("secp256r1"));
      return generator.generateKeyPair();
    } catch (GeneralSecurityException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
