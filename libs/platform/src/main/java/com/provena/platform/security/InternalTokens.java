package com.provena.platform.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.provena.spec.SpecJson;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/** Issues and reads the two-minute tokens that services use to call each other. */
@Component
public class InternalTokens {

  static final String ISSUER = "provena-internal";
  private static final Duration LIFETIME = Duration.ofMinutes(2);

  private final AuthSettings settings;
  private final JwtDecoder decoder;

  public InternalTokens(AuthSettings settings) {
    this.settings = settings;
    SecretKey key = new SecretKeySpec(secretBytes(), "HmacSHA256");
    this.decoder = NimbusJwtDecoder.withSecretKey(key).build();
  }

  /** The token works only at the named service, so a stolen one cannot be used elsewhere. */
  public String issue(String audience, Caller caller) {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .audience(audience)
            .subject(caller.userId())
            .claim("name", caller.name())
            .claim("tenant_id", caller.tenantId().toString())
            .claim("roles", List.copyOf(caller.roles()))
            .claim("scope", "internal")
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(LIFETIME)))
            .build();
    return sign(claims);
  }

  /** A token for code inside a sandbox. It opens only the sandbox paths of the two gateways. */
  public String issueForSandbox(Caller caller, SandboxRun run, Duration lifetime) {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .audience(List.of("model-gateway", "tool-gateway"))
            .subject(caller.userId())
            .claim("tenant_id", caller.tenantId().toString())
            .claim("roles", List.copyOf(caller.roles()))
            .claim("scope", "sandbox")
            .claim("sandbox_run", SpecJson.write(run))
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(lifetime)))
            .build();
    return sign(claims);
  }

  Jwt read(String token) {
    Jwt jwt = decoder.decode(token);
    if (!jwt.getAudience().contains(settings.serviceName())) {
      throw new BadJwtException("This token is for another service");
    }
    return jwt;
  }

  private String sign(JWTClaimsSet claims) {
    try {
      SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
      token.sign(new MACSigner(secretBytes()));
      return token.serialize();
    } catch (JOSEException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  private byte[] secretBytes() {
    return settings.internalSecret().getBytes(StandardCharsets.UTF_8);
  }
}
