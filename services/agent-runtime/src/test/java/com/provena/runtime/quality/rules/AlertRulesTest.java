package com.provena.runtime.quality.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.runtime.quality.model.LiveCheck;
import com.provena.runtime.quality.model.RecentScore;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class AlertRulesTest {

  private static final LiveCheck CHECK = new LiveCheck(20, 0.7);

  @Test
  void aFewBadRunsAreNotATrendYet() {
    RecentScore few = new RecentScore("task_done", 0.2, 4);
    RecentScore enough = new RecentScore("no_waste", 0.6, 5);
    assertThat(AlertRules.tooLow(CHECK, List.of(few, enough))).containsExactly(enough);
    assertThat(AlertRules.goodAgain(CHECK, List.of(few, enough))).isEmpty();
  }

  @Test
  void anAlertEndsWhenTheLimitIsReachedAgain() {
    RecentScore good = new RecentScore("task_done", 0.7, 10);
    assertThat(AlertRules.goodAgain(CHECK, List.of(good))).containsExactly(good);
    assertThat(AlertRules.tooLow(CHECK, List.of(good))).isEmpty();
  }

  @Test
  void withoutALimitNobodyIsTold() {
    RecentScore bad = new RecentScore("task_done", 0.1, 10);
    assertThat(AlertRules.tooLow(new LiveCheck(100, null), List.of(bad))).isEmpty();
  }

  @Test
  void aboutTheChosenShareOfRunsIsPicked() {
    long picked = Stream.generate(UUID::randomUUID).limit(10_000).filter(CHECK::takes).count();
    assertThat(picked).isBetween(1_700L, 2_300L);
    assertThat(LiveCheck.OFF.takes(UUID.randomUUID())).isFalse();
  }
}
