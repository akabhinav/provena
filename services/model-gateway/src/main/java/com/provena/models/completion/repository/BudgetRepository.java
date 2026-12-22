package com.provena.models.completion.repository;

import com.provena.models.completion.model.BudgetLine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

/** Counts reserved and used tokens in Valkey. Each change is one atomic script. */
@Repository
public class BudgetRepository {

  private final StringRedisTemplate valkey;
  private final RedisScript<Long> reserve =
      RedisScript.of(new ClassPathResource("reserve.lua"), Long.class);
  private final RedisScript<Long> settle =
      RedisScript.of(new ClassPathResource("settle.lua"), Long.class);

  public BudgetRepository(StringRedisTemplate valkey) {
    this.valkey = valkey;
  }

  /** Reserves tokens in every budget, or in none. Returns the first full budget. */
  public Optional<BudgetLine> reserve(List<BudgetLine> lines, long tokens) {
    List<String> values = new ArrayList<>();
    values.add(String.valueOf(tokens));
    for (BudgetLine line : lines) {
      values.add(String.valueOf(line.limit()));
      values.add(String.valueOf(line.lifetimeSeconds()));
    }
    Long full = valkey.execute(reserve, keysOf(lines), values.toArray());
    return full == null || full == 0
        ? Optional.empty()
        : Optional.of(lines.get(full.intValue() - 1));
  }

  public void settle(List<BudgetLine> lines, long reserved, long used) {
    valkey.execute(settle, keysOf(lines), String.valueOf(used - reserved));
  }

  public boolean isMissing(BudgetLine line) {
    return !Boolean.TRUE.equals(valkey.hasKey(line.key()));
  }

  /** Fills an empty counter from the saved records. Another copy may already have done it. */
  public void startWith(BudgetLine line, long used) {
    Duration lifetime = Duration.ofSeconds(line.lifetimeSeconds());
    valkey.opsForValue().setIfAbsent(line.key(), String.valueOf(used), lifetime);
  }

  private List<String> keysOf(List<BudgetLine> lines) {
    return lines.stream().map(BudgetLine::key).toList();
  }
}
