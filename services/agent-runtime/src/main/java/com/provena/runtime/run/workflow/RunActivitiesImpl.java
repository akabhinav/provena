package com.provena.runtime.run.workflow;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.approval.model.AskPerson;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.approval.service.AskPersonService;
import com.provena.runtime.channel.service.ReplyService;
import com.provena.runtime.memory.service.RememberService;
import com.provena.runtime.quality.service.MeasureLiveRunService;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.TeamPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.service.FinishRunService;
import com.provena.runtime.run.service.PrepareRunService;
import com.provena.runtime.run.service.ReadSkillService;
import com.provena.runtime.run.service.RunNotesService;
import com.provena.runtime.run.service.TeamRunService;
import com.provena.runtime.run.service.TeamTalkService;
import com.provena.runtime.trial.service.CompareTrialService;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Connects a run's record keeping to the services that do it. */
@Component
public class RunActivitiesImpl implements RunActivities {

  private final PrepareRunService prepareRunService;
  private final RunNotesService runNotesService;
  private final AskPersonService askPersonService;
  private final TeamRunService teamRunService;
  private final TeamTalkService teamTalkService;
  private final FinishRunService finishRunService;
  private final ReplyService replyService;
  private final RememberService rememberService;
  private final ReadSkillService readSkillService;
  private final CompareTrialService compareTrialService;
  private final MeasureLiveRunService measureLiveRunService;

  public RunActivitiesImpl(
      PrepareRunService prepareRunService,
      RunNotesService runNotesService,
      AskPersonService askPersonService,
      TeamRunService teamRunService,
      TeamTalkService teamTalkService,
      FinishRunService finishRunService,
      ReplyService replyService,
      RememberService rememberService,
      ReadSkillService readSkillService,
      CompareTrialService compareTrialService,
      MeasureLiveRunService measureLiveRunService) {
    this.prepareRunService = prepareRunService;
    this.runNotesService = runNotesService;
    this.askPersonService = askPersonService;
    this.teamRunService = teamRunService;
    this.teamTalkService = teamTalkService;
    this.finishRunService = finishRunService;
    this.replyService = replyService;
    this.rememberService = rememberService;
    this.readSkillService = readSkillService;
    this.compareTrialService = compareTrialService;
    this.measureLiveRunService = measureLiveRunService;
  }

  @Override
  public RunSetup prepare(RunPlan plan) {
    return ActivityFailures.translate(() -> prepareRunService.prepare(plan));
  }

  @Override
  public Map<String, Object> readInput(RunPlan plan) {
    return ActivityFailures.translate(() -> prepareRunService.readInput(plan));
  }

  @Override
  public ContentRef saveInstruction(RunPlan plan, String stepKey, String text) {
    return ActivityFailures.translate(() -> runNotesService.saveInstruction(plan, stepKey, text));
  }

  @Override
  public ToolStep saveRefusal(ToolAsk ask, String reason) {
    return ActivityFailures.translate(() -> runNotesService.saveRefusal(ask, reason));
  }

  @Override
  public ContentRef saveAnswer(RunPlan plan, String text) {
    return ActivityFailures.translate(() -> runNotesService.saveAnswer(plan, text));
  }

  @Override
  public UUID askPerson(AskPerson question) {
    return ActivityFailures.translate(() -> askPersonService.ask(question));
  }

  @Override
  public void remind(RunPlan plan, UUID approvalId, boolean isEscalation) {
    run(() -> askPersonService.remind(plan, approvalId, isEscalation));
  }

  @Override
  public PersonDecision expire(RunPlan plan, UUID approvalId) {
    return ActivityFailures.translate(() -> askPersonService.expire(plan, approvalId));
  }

  @Override
  public TeamPlan prepareTeamRun(TeamAsk ask) {
    return ActivityFailures.translate(() -> teamRunService.prepare(ask));
  }

  @Override
  public ToolStep saveTeamAnswer(ToolAsk ask, RunResult result) {
    return ActivityFailures.translate(() -> teamRunService.saveAnswer(ask, result));
  }

  @Override
  public ToolStep tellColleague(ToolAsk ask) {
    return ActivityFailures.translate(() -> teamTalkService.tell(ask));
  }

  @Override
  public ToolStep useMemory(ToolAsk ask) {
    return ActivityFailures.translate(() -> rememberService.use(ask));
  }

  @Override
  public ToolStep readSkill(ToolAsk ask) {
    return ActivityFailures.translate(() -> readSkillService.read(ask));
  }

  @Override
  public @Nullable ContentRef readNews(RunPlan plan, String stepKey) {
    return ActivityFailures.translate(() -> teamTalkService.takeNews(plan, stepKey));
  }

  @Override
  public void noteWait(RunPlan plan, String stepKey, long untilMillis) {
    run(() -> runNotesService.saveWait(plan, stepKey, untilMillis));
  }

  @Override
  public void finish(RunPlan plan, RunResult result) {
    run(() -> {
      finishRunService.finish(plan, result);
      rememberService.saveCase(plan, result);
    });
  }

  @Override
  public void reply(RunPlan plan, RunResult result) {
    run(() -> replyService.reply(plan, result));
  }

  @Override
  public void compareWithPeople(RunPlan plan, RunResult result) {
    run(() -> compareTrialService.compare(plan, result));
  }

  @Override
  public void measure(RunPlan plan, RunResult result) {
    run(() -> measureLiveRunService.measure(plan, result));
  }

  private void run(Runnable work) {
    ActivityFailures.translate(() -> {
      work.run();
      return true;
    });
  }
}
