package com.provena.runtime.run.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.RunPlan.Rehearsal;
import org.junit.jupiter.api.Test;

class RehearsalTest {

  private static final ContentRef ANSWERS = new ContentRef("answers", 1, false);

  @Test
  void theFirstAttemptOfATestStillGetsItsPreparedAnswers() {
    assertThat(new Rehearsal(ANSWERS, true, 0).playsApps()).isFalse();
    assertThat(Rehearsal.tryingOut(ANSWERS).playsApps()).isTrue();
  }
}
