package com.provena.studio;

import com.provena.platform.PlatformConfig;
import com.provena.platform.signing.TextSigner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** Where people build, test and publish agents. */
@SpringBootApplication
@Import(PlatformConfig.class)
public class StudioApp {
  public static void main(String[] args) {
    SpringApplication.run(StudioApp.class, args);
  }

  /** Only this service can sign. The run side can only check. */
  @Bean
  TextSigner textSigner(@Value("${provena.signing.private-key}") String privateKey) {
    return new TextSigner(privateKey);
  }
}
