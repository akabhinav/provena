package com.provena.platform;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;

/** Reads decimal numbers exactly, because many of them are money. */
@Configuration
public class JsonConfig {

  @Bean
  JsonMapperBuilderCustomizer exactNumbers() {
    return builder -> builder.enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
  }
}
