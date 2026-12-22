package com.provena.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** Reads tokens of a small sign-in server that also serves other apps. */
class SignInTokenTest {

  private static final String ISSUER = "http://issuer";

  private static RSAKey key;
  private static HttpServer signInServer;
  private static JwtDecoder decoder;

  @BeforeAll
  static void start() throws Exception {
    key = new RSAKeyGenerator(2048).keyID("one").generate();
    byte[] publicKeys = new JWKSet(key.toPublicJWK()).toString().getBytes();
    signInServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    signInServer.createContext(
        "/certs",
        exchange -> {
          exchange.sendResponseHeaders(200, publicKeys.length);
          exchange.getResponseBody().write(publicKeys);
          exchange.close();
        });
    signInServer.start();
    String keys = "http://localhost:" + signInServer.getAddress().getPort() + "/certs";
    AuthSettings settings =
        new AuthSettings(ISSUER, keys, "provena", "a-test-secret-of-32-characters-ok", "tools");
    decoder = new SecurityConfig().jwtDecoder(settings, new InternalTokens(settings));
  }

  @AfterAll
  static void stop() {
    signInServer.stop(0);
  }

  @Test
  void aTokenForProvenaIsAccepted() throws Exception {
    assertThat(decoder.decode(token(ISSUER, "provena")).getSubject()).isEqualTo("asha");
  }

  @Test
  void aTokenForAnotherAppOrFromAnotherServerIsRefused() throws Exception {
    String forAnotherApp = token(ISSUER, "holiday-planner");
    String fromAnotherServer = token("http://other", "provena");

    assertThatThrownBy(() -> decoder.decode(forAnotherApp)).isInstanceOf(JwtException.class);
    assertThatThrownBy(() -> decoder.decode(fromAnotherServer)).isInstanceOf(JwtException.class);
  }

  private static String token(String issuer, String audience) throws Exception {
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .issuer(issuer)
            .audience(audience)
            .subject("asha")
            .expirationTime(Date.from(Instant.now().plusSeconds(60)))
            .build();
    SignedJWT token =
        new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("one").build(), claims);
    token.sign(new RSASSASigner(key));
    return token.serialize();
  }
}
