package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.TestCase.SimulatedPerson;
import com.provena.contract.knowledge.MessageAnswer;
import com.provena.contract.knowledge.MessageQuestion;
import com.provena.contract.knowledge.MessageQuestion.Line;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.model.Talk;
import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.RunContentService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets a model play the person in a test, and reads back what both sides said. */
@Service
public class TalkService {

  private final RunRepository runRepository;
  private final RunContentService contentService;
  private final KnowledgeClient knowledgeClient;
  private final TenantSession tenantSession;

  public TalkService(
      RunRepository runRepository,
      RunContentService contentService,
      KnowledgeClient knowledgeClient,
      TenantSession tenantSession) {
    this.runRepository = runRepository;
    this.contentService = contentService;
    this.knowledgeClient = knowledgeClient;
    this.tenantSession = tenantSession;
  }

  /** The turns must all have an answer. */
  public Talk read(UUID tenantId, List<RunResult> turns) {
    List<Line> lines = new ArrayList<>();
    for (RunResult turn : turns) {
      RunRow run = require(tenantId, turn.runId());
      lines.add(new Line(true, contentService.load(tenantId, run.input())));
      lines.add(
          new Line(false, contentService.load(tenantId, Objects.requireNonNull(turn.answer()))));
    }
    return new Talk(lines);
  }

  /** Nothing if the person has what they want, or has given up. */
  Optional<String> nextMessage(Caller caller, SimulatedPerson person, List<RunResult> turns) {
    MessageQuestion question =
        new MessageQuestion(person.who(), person.goal(), read(caller.tenantId(), turns).lines());
    MessageAnswer answer = knowledgeClient.nextMessage(caller, question);
    return answer.isDone() ? Optional.empty() : Optional.of(answer.message());
  }

  private RunRow require(UUID tenantId, UUID runId) {
    return tenantSession
        .inTransaction(tenantId, () -> runRepository.find(tenantId, runId))
        .orElseThrow(() -> new NotFoundException("The run"));
  }
}
