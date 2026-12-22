package com.provena.platform.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.provena.spec.SpecJson;
import java.security.interfaces.ECPrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Issues and reads the two-minute tokens that services use to call each other. Each service signs
 * with a key of its own, so a stolen key opens only what that one service may do.
 */
@Component
public class InternalTokens {

  static final String ISSUER = "provena-internal";
  private static final Duration LIFETIME = Duration.ofMinutes(2);
  // Only this service starts sandboxes, so only it can give them a token.
  private static final String STARTS_SANDBOXES = "agent-runtime";

  private final String serviceName;
  private final @Nullable ECPrivateKey ownKey;
  private final JwtDecoder decoder;

  public InternalTokens(AuthSettings auth, InternalSettings settings) {
    this.serviceName = auth.serviceName();
    String key = settings.privateKey();
    this.ownKey = key == null || key.isBlank() ? null : ServiceKeys.privateKey(key);
    this.decoder = decoder(settings);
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
    if (!jwt.getAudience().contains(serviceName)) {
      throw new BadJwtException("This token is for another service");
    }
    // The signature was checked with the key of this name. Without a name, nobody vouches for it.
    Object sender = jwt.getHeaders().get("kid");
    if (sender == null) {
      throw new BadJwtException("This token does not say who made it");
    }
    if ("sandbox".equals(jwt.getClaimAsString("scope")) && !STARTS_SANDBOXES.equals(sender)) {
      throw new BadJwtException("This service cannot give a token to a sandbox");
    }
    return jwt;
  }

  private static JwtDecoder decoder(InternalSettings settings) {
    String publicKeys = settings.publicKeys() == null ? "" : settings.publicKeys();
    JWKSet callers = ServiceKeys.publicKeys(publicKeys, settings.callers());
    DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
    processor.setJWSKeySelector(
        new JWSVerificationKeySelector<>(JWSAlgorithm.ES256, new ImmutableJWKSet<>(callers)));
    // Spring checks the times itself.
    processor.setJWTClaimsSetVerifier((claims, context) -> {});
    return new NimbusJwtDecoder(processor);
  }

  private String sign(JWTClaimsSet claims) {
    if (ownKey == null) {
      throw new IllegalStateException(serviceName + " has no key, so it cannot call others");
    }
    try {
      JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(serviceName).build();
      SignedJWT token = new SignedJWT(header, claims);
      token.sign(new ECDSASigner(ownKey));
      return token.serialize();
    } catch (JOSEException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
