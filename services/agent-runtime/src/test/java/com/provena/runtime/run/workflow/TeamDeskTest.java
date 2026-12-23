package com.provena.runtime.run.workflow;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import io.temporal.failure.ApplicationFailure;
import java.util.List;
import org.junit.jupiter.api.Test;

class TeamDeskTest {

  /** Without this, a stop in the wrong moment broke the run of the lead, and it hung for ever. */
  @Test
  void aMemberThatJustEndedDoesNotKeepTheOthersFromStopping() {
    AgentRunWorkflow ended = mock(AgentRunWorkflow.class);
    AgentRunWorkflow working = mock(AgentRunWorkflow.class);
    doThrow(ApplicationFailure.newFailure("NOT_FOUND", "signal_failed")).when(ended).stop("Stop");

    TeamDesk.stopEach(List.of(ended, working), "Stop");

    verify(working).stop("Stop");
  }
}
