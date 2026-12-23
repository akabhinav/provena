package com.provena.platform.security;

import com.nimbusds.jwt.SignedJWT;
import java.text.ParseException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

/** Checks the token on every request. Internal paths accept only tokens from our own services. */
@Configuration
public class SecurityConfig {

  private static final String HOOKS = "/v1/hooks/";

  private static final String[] OPEN_PATHS = {
    "/actuator/health/**", "/actuator/prometheus", "/openapi/**", HOOKS + "**"
  };

  @Bean
  SecurityFilterChain security(HttpSecurity http, JwtDecoder decoder) throws Exception {
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(requests ->
            requests
                .requestMatchers(OPEN_PATHS)
                .permitAll()
                .requestMatchers("/internal/**")
                .hasAuthority("SCOPE_internal")
                .requestMatchers("/sandbox/**")
                .hasAuthority("SCOPE_sandbox")
                .anyRequest()
                .access(
                    (user, request) -> new AuthorizationDecision(isPersonOrService(user.get()))))
        .oauth2ResourceServer(
            server -> server.bearerTokenResolver(tokenResolver()).jwt(jwt -> jwt.decoder(decoder)))
        .build();
  }

  /** The senders of outside events have secrets of their own. Those are not our tokens. */
  private static BearerTokenResolver tokenResolver() {
    DefaultBearerTokenResolver usual = new DefaultBearerTokenResolver();
    return request -> request.getServletPath().startsWith(HOOKS) ? null : usual.resolve(request);
  }

  @Bean
  JwtDecoder jwtDecoder(AuthSettings settings, InternalTokens internalTokens) {
    NimbusJwtDecoder people = NimbusJwtDecoder.withJwkSetUri(settings.jwksUri()).build();
    // The sign-in server also makes tokens for other apps. Those must not open Provena.
    people.setJwtValidator(
        JwtValidators.createDefaultWithValidators(
            new JwtIssuerValidator(settings.issuer()),
            new JwtAudienceValidator(settings.audience())));
    return token ->
        isInternal(token) ? internalTokens.read(token) : withoutScope(people.decode(token));
  }

  /** Code in a sandbox holds a valid token too, so it must be kept out of the normal paths. */
  private boolean isPersonOrService(Authentication user) {
    return user instanceof JwtAuthenticationToken
        && user.getAuthorities().stream()
            .noneMatch(authority -> "SCOPE_sandbox".equals(authority.getAuthority()));
  }

  /** A sign-in token never counts as internal, whatever scopes the identity server put in it. */
  private Jwt withoutScope(Jwt jwt) {
    return Jwt.withTokenValue(jwt.getTokenValue())
        .headers(headers -> headers.putAll(jwt.getHeaders()))
        .claims(claims -> claims.putAll(jwt.getClaims()))
        .claim("scope", "")
        .claim("scp", "")
        .build();
  }

  private boolean isInternal(String token) {
    try {
      return InternalTokens.ISSUER.equals(SignedJWT.parse(token).getJWTClaimsSet().getIssuer());
    } catch (ParseException notAToken) {
      throw new BadJwtException("The token cannot be read");
    }
  }
}
