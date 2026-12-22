package com.provena.models.completion.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.models.completion.model.BudgetLine;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

class BudgetRepositoryTest {

  private static final GenericContainer<?> VALKEY =
      new GenericContainer<>(DockerImageName.parse("valkey/valkey:9.2.2-alpine"))
          .withExposedPorts(6379);
  private static LettuceConnectionFactory connection;
  private static BudgetRepository budgets;

  @BeforeAll
  static void connect() {
    VALKEY.start();
    connection = new LettuceConnectionFactory(VALKEY.getHost(), VALKEY.getMappedPort(6379));
    connection.start();
    budgets = new BudgetRepository(new StringRedisTemplate(connection));
  }

  @AfterAll
  static void disconnect() {
    connection.destroy();
    VALKEY.stop();
  }

  @Test
  void aThousandRequestsAtOnceNeverPassTheLimit() throws Exception {
    BudgetLine line = new BudgetLine(BudgetLine.Kind.TENANT_DAY, "crowd", 100, 60);
    AtomicInteger reserved = new AtomicInteger();
    try (ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor()) {
      for (int call = 0; call < 1000; call++) {
        callers.submit(() -> {
          if (budgets.reserve(List.of(line), 1).isEmpty()) {
            reserved.incrementAndGet();
          }
        });
      }
    }
    assertThat(reserved.get()).isEqualTo(100);
  }

  @Test
  void aFullBudgetReservesNothingInTheOthers() {
    BudgetLine roomy = new BudgetLine(BudgetLine.Kind.TENANT_DAY, "roomy", 100, 60);
    BudgetLine tight = new BudgetLine(BudgetLine.Kind.PROVIDER_MINUTE, "tight", 5, 60);

    assertThat(budgets.reserve(List.of(roomy, tight), 10)).contains(tight);
    assertThat(budgets.reserve(List.of(roomy), 100)).isEmpty();
  }

  @Test
  void unusedTokensComeBack() {
    BudgetLine line = new BudgetLine(BudgetLine.Kind.TENANT_DAY, "returned", 100, 60);
    budgets.reserve(List.of(line), 100);
    budgets.settle(List.of(line), 100, 30);

    assertThat(budgets.reserve(List.of(line), 70)).isEmpty();
    assertThat(budgets.reserve(List.of(line), 1)).contains(line);
  }
}
