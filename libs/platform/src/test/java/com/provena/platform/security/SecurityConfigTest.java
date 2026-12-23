package com.provena.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import com.provena.spec.RunMode;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/** Sends real requests through the security filters with each kind of token. */
@SpringJUnitWebConfig
class SecurityConfigTest {

  private static final Caller CALLER = new Caller(UUID.randomUUID(), "user-1", "User", Set.of());

  @Autowired private WebApplicationContext context;
  @Autowired private TestKeys keys;
  private InternalTokens tokens;
  private MockMvc web;

  @BeforeEach
  void setUp() {
    tokens = keys.tokensOf("agent-runtime");
    web = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }

  @Test
  void aSandboxTokenOpensOnlySandboxPaths() throws Exception {
    SandboxRun run =
        new SandboxRun(
            UUID.randomUUID(),
            UUID.randomUUID(),
            1,
            RunMode.LIVE,
            1000,
            BigDecimal.TEN,
            "INR",
            null,
            null);
    String token = tokens.issueForSandbox(CALLER, run, Duration.ofMinutes(5));

    assertThat(statusOf("/sandbox/page", token)).isEqualTo(200);
    assertThat(statusOf("/internal/page", token)).isEqualTo(403);
    assertThat(statusOf("/v1/page", token)).isEqualTo(403);
  }

  @Test
  void aServiceTokenDoesNotOpenSandboxPaths() throws Exception {
    String token = tokens.issue("tool-gateway", CALLER);

    assertThat(statusOf("/internal/page", token)).isEqualTo(200);
    assertThat(statusOf("/sandbox/page", token)).isEqualTo(403);
  }

  @Test
  void aRequestWithoutATokenIsRefused() throws Exception {
    assertThat(
            web.perform(MockMvcRequestBuilders.get("/v1/page"))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
  }

  @Test
  void aTokenForAnotherServiceIsRefused() throws Exception {
    assertThat(statusOf("/internal/page", tokens.issue("model-gateway", CALLER))).isEqualTo(401);
  }

  private int statusOf(String path, String token) throws Exception {
    return web.perform(MockMvcRequestBuilders.get(path).header("Authorization", "Bearer " + token))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  @Configuration
  @EnableWebMvc
  @EnableWebSecurity
  @Import(SecurityConfig.class)
  static class Setup {
    @Bean
    AuthSettings settings() {
      return new AuthSettings("http://issuer", "http://issuer/certs", "provena", "tool-gateway");
    }

    @Bean
    TestKeys keys() {
      return new TestKeys();
    }

    @Bean
    InternalTokens internalTokens(TestKeys keys) {
      return keys.tokensOf("tool-gateway", "agent-runtime");
    }

    @Bean
    Pages pages() {
      return new Pages();
    }
  }

  @RestController
  static class Pages {
    @GetMapping({"/v1/page", "/internal/page", "/sandbox/page"})
    String page() {
      return "ok";
    }
  }
}
