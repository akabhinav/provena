package com.provena.studio.release.rules;

import com.provena.release.model.Deployment;
import com.provena.spec.RunMode;
import com.provena.studio.release.model.ChangeDeployment;

/** Decides which changes to a published agent need more than its builder. */
public final class DeploymentRules {

  private DeploymentRules() {}

  /**
   * An agent in live mode acts by itself. So a manager decides which version that is, and whether
   * it goes on after a pause. Pausing it must stay easy for everybody.
   */
  public static boolean needsManager(Deployment current, ChangeDeployment request) {
    boolean onlyPauses =
        request.isPaused()
            && request.mode() == current.mode()
            && request.liveVersion() == current.liveVersion();
    return request.mode() == RunMode.LIVE && !onlyPauses;
  }
}
