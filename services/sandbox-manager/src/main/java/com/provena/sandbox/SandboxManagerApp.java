package com.provena.sandbox;

import com.provena.platform.NoDatabaseConfig;
import com.provena.sandbox.job.model.SandboxSettings;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Import;

/** Runs code, browsers and customers' own agents in throwaway containers. */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, FlywayAutoConfiguration.class})
@Import(NoDatabaseConfig.class)
@EnableConfigurationProperties(SandboxSettings.class)
public class SandboxManagerApp {
  public static void main(String[] args) {
    SpringApplication.run(SandboxManagerApp.class, args);
  }
}
