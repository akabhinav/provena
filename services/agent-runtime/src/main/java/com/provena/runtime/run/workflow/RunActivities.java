package com.provena.runtime.run.workflow;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.approval.model.AskPerson;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.TeamPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import io.temporal.activity.ActivityInterface;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Keeps the records of a run. */
@ActivityInterface
public interface RunActivities {
  RunSetup prepare(RunPlan plan);

  /** Reads the input as values, for a fixed workflow. */
  Map<String, Object> readInput(RunPlan plan);

  ContentRef saveInstruction(RunPlan plan, String stepKey, String text);

  /** Tells the model why an action did not happen. */
  ToolStep saveRefusal(ToolAsk ask, String reason);

  ContentRef saveAnswer(RunPlan plan, String text);

  UUID askPerson(AskPerson question);

  void remind(RunPlan plan, UUID approvalId, boolean isEscalation);

  /** Ends the wait. If a person decided at the last moment, their decision counts. */
  PersonDecision expire(RunPlan plan, UUID approvalId);

  TeamPlan prepareTeamRun(TeamAsk ask);

  ToolStep saveTeamAnswer(ToolAsk ask, RunResult result);

  /** Leaves a note for another agent of the same case. */
  ToolStep tellColleague(ToolAsk ask);

  /** Saves, finds or forgets something that the agent remembers. */
  ToolStep useMemory(ToolAsk ask);

  ToolStep readSkill(ToolAsk ask);

  /** New notes from other agents as one message, or nothing. */
  @Nullable ContentRef readNews(RunPlan plan, String stepKey);

  /** Shows in the timeline that the run waits, and until when. */
  void noteWait(RunPlan plan, String stepKey, long untilMillis);

  void finish(RunPlan plan, RunResult result);

  void reply(RunPlan plan, RunResult result);

  void compareWithPeople(RunPlan plan, RunResult result);

  /** Lets the judge measure a real run, if this one is picked. */
  void measure(RunPlan plan, RunResult result);
}
