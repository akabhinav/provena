package com.provena.tools;

import com.provena.platform.PlatformConfig;
import com.provena.release.ReleaseConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/** Checks and performs every action an agent takes in a business app. */
@SpringBootApplication
@Import({PlatformConfig.class, ReleaseConfig.class})
public class ToolGatewayApp {
  public static void main(String[] args) {
    SpringApplication.run(ToolGatewayApp.class, args);
  }
}
