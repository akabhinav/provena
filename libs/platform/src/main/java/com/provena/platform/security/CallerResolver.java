package com.provena.platform.security;

import com.provena.platform.error.NotAllowedException;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Gives controllers a Caller or a SandboxRun, taken from the token that was just checked. */
@Component
public class CallerResolver implements HandlerMethodArgumentResolver {

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getParameterType() == Caller.class
        || parameter.getParameterType() == SandboxRun.class;
  }

  @Override
  public Object resolveArgument(
      MethodParameter parameter,
      @Nullable ModelAndViewContainer view,
      NativeWebRequest request,
      @Nullable WebDataBinderFactory binder) {
    if (SecurityContextHolder.getContext().getAuthentication()
        instanceof JwtAuthenticationToken authentication) {
      Jwt token = authentication.getToken();
      return parameter.getParameterType() == Caller.class
          ? callerFrom(token)
          : SpecJson.read(token.getClaimAsString("sandbox_run"), SandboxRun.class);
    }
    throw new NotAllowedException("Sign in first");
  }

  private Caller callerFrom(Jwt token) {
    String tenantId = token.getClaimAsString("tenant_id");
    if (tenantId == null) {
      throw new NotAllowedException("Your account does not belong to a company yet");
    }
    List<String> roles = token.getClaimAsStringList("roles");
    String name = token.getClaimAsString("name");
    return new Caller(
        UUID.fromString(tenantId),
        token.getSubject(),
        name == null ? token.getSubject() : name,
        roles == null ? Set.of() : Set.copyOf(roles));
  }
}
