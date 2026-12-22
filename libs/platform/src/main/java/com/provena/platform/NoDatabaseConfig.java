package com.provena.platform;

import com.provena.platform.error.ErrorHandler;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.security.CallerResolver;
import com.provena.platform.security.InternalTokens;
import com.provena.platform.security.SecurityConfig;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * The part of the platform for a service that keeps nothing: sign-in, errors and internal calls.
 */
@Configuration
@ConfigurationPropertiesScan("com.provena.platform.security")
@Import({
  JsonConfig.class,
  ApiPagesConfig.class,
  SecurityConfig.class,
  InternalTokens.class,
  CallerResolver.class,
  OutsideAddressCheck.class,
  ErrorHandler.class
})
public class NoDatabaseConfig implements WebMvcConfigurer {

  private final CallerResolver callerResolver;

  public NoDatabaseConfig(CallerResolver callerResolver) {
    this.callerResolver = callerResolver;
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(callerResolver);
  }
}
