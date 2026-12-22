package com.provena.runtime;

import com.provena.platform.PlatformConfig;
import com.provena.release.ReleaseConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/** Runs agents: it starts runs, keeps them going through crashes, and asks people when needed. */
@SpringBootApplication
@Import({PlatformConfig.class, ReleaseConfig.class})
public class AgentRuntimeApp {
  public static void main(String[] args) {
    SpringApplication.run(AgentRuntimeApp.class, args);
  }
}
