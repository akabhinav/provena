package com.provena.models;

import com.provena.platform.PlatformConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Import;

/** One door to every model, with shared budgets and a tested fallback. */
@SpringBootApplication
@Import(PlatformConfig.class)
@ConfigurationPropertiesScan
public class ModelGatewayApp {
  public static void main(String[] args) {
    SpringApplication.run(ModelGatewayApp.class, args);
  }
}
