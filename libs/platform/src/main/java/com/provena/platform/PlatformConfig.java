package com.provena.platform;

import com.provena.platform.security.CallerResolver;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Everything a service gets by importing this one class. */
@Configuration
@EnableScheduling
@ComponentScan("com.provena.platform")
@ConfigurationPropertiesScan("com.provena.platform")
public class PlatformConfig implements WebMvcConfigurer {

  private final CallerResolver callerResolver;

  public PlatformConfig(CallerResolver callerResolver) {
    this.callerResolver = callerResolver;
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(callerResolver);
  }
}
