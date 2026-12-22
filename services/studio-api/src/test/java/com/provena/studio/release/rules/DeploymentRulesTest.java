package com.provena.studio.release.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.release.model.Deployment;
import com.provena.spec.RunMode;
import com.provena.studio.release.model.ChangeDeployment;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeploymentRulesTest {

  private static final Deployment LIVE = new Deployment(UUID.randomUUID(), 2, RunMode.LIVE, false);
  private static final Deployment PAUSED = new Deployment(UUID.randomUUID(), 2, RunMode.LIVE, true);

  @Test
  void anybodyMayPauseALiveAgentButOnlyAManagerStartsItAgain() {
    assertThat(needsManager(LIVE, 2, RunMode.LIVE, true)).isFalse();
    assertThat(needsManager(PAUSED, 2, RunMode.LIVE, false)).isTrue();
  }

  @Test
  void anotherVersionOfALiveAgentNeedsAManager() {
    assertThat(needsManager(LIVE, 1, RunMode.LIVE, false)).isTrue();
    assertThat(needsManager(LIVE, 1, RunMode.LIVE, true)).isTrue();
  }

  @Test
  void aBuilderMayAlwaysGoBackToSuggestMode() {
    assertThat(needsManager(LIVE, 2, RunMode.SUGGEST, false)).isFalse();
  }

  private static boolean needsManager(
      Deployment current, int version, RunMode mode, boolean isPaused) {
    return DeploymentRules.needsManager(current, new ChangeDeployment(version, mode, isPaused));
  }
}
