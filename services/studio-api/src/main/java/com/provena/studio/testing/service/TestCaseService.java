package com.provena.studio.testing.service;

import com.provena.contract.evaluation.TestCase;
import com.provena.contract.run.RunRecord;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.testing.client.RunRecordClient;
import com.provena.studio.testing.model.ImportCases;
import com.provena.studio.testing.model.SaveTestCase;
import com.provena.studio.testing.model.SavedTestCase;
import com.provena.studio.testing.repository.TestCaseRepository;
import com.provena.studio.testing.rules.ImportRules;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Keeps the test cases of an agent. */
@Service
public class TestCaseService {

  /** Each case runs several times in each test, so a longer list would take too long. */
  private static final int MOST_CASES = 150;

  private final TestCaseRepository testCaseRepository;
  private final BuildAgentService buildAgentService;
  private final TenantSession tenantSession;
  private final RunRecordClient runRecordClient;

  public TestCaseService(
      TestCaseRepository testCaseRepository,
      BuildAgentService buildAgentService,
      TenantSession tenantSession,
      RunRecordClient runRecordClient) {
    this.testCaseRepository = testCaseRepository;
    this.buildAgentService = buildAgentService;
    this.tenantSession = tenantSession;
    this.runRecordClient = runRecordClient;
  }

  public List<SavedTestCase> list(Caller caller, UUID agentId) {
    buildAgentService.require(caller.tenantId(), agentId);
    return tenantSession.inTransaction(
        caller.tenantId(), () -> testCaseRepository.findAll(caller.tenantId(), agentId));
  }

  public SavedTestCase save(Caller caller, UUID agentId, SaveTestCase request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    buildAgentService.require(caller.tenantId(), agentId);
    TestCase content = request.content();
    if (content.name() == null || content.input() == null || content.expects() == null) {
      throw new InvalidRequestException("A test case needs a name, an input and what you expect");
    }
    UUID caseId = content.caseId() == null ? UUID.randomUUID() : content.caseId();
    SavedTestCase saved =
        new SavedTestCase(
            agentId,
            SavedTestCase.withId(content, caseId),
            SavedTestCase.Origin.PERSON,
            request.isConfirmed());
    add(caller.tenantId(), saved);
    return saved;
  }

  public void delete(Caller caller, UUID agentId, UUID caseId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    tenantSession.inTransaction(
        caller.tenantId(), () -> testCaseRepository.delete(caller.tenantId(), agentId, caseId));
  }

  /**
   * The person still has to say what the right answer would have been, so it starts unconfirmed.
   */
  public SavedTestCase addFromRun(Caller caller, UUID agentId, UUID runId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    RunRecord run = runRecordClient.read(caller, runId);
    if (!run.agentId().equals(agentId)) {
      throw new InvalidRequestException("This run belongs to another agent");
    }
    String name = "From a run: " + ImportRules.nameFrom(run.input());
    TestCase.Expectation expects =
        new TestCase.Expectation(null, null, null, null, null, null, null);
    TestCase content =
        new TestCase(
            UUID.randomUUID(), name, run.input(), run.toolAnswers(), false, expects, false);
    SavedTestCase saved = new SavedTestCase(agentId, content, SavedTestCase.Origin.RUN, false);
    add(caller.tenantId(), saved);
    return saved;
  }

  /** People wrote these answers themselves, so the cases count at once. */
  public List<SavedTestCase> addFromTable(Caller caller, UUID agentId, ImportCases request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    Set<String> known =
        list(caller, agentId).stream()
            .map(saved -> saved.content().input().strip())
            .collect(Collectors.toSet());
    List<SavedTestCase> added =
        ImportRules.casesFrom(request.rows(), known).stream()
            .map(test -> new SavedTestCase(agentId, test, SavedTestCase.Origin.TABLE, true))
            .toList();
    if (known.size() + added.size() > MOST_CASES) {
      throw new InvalidRequestException("An agent can have at most " + MOST_CASES + " test cases");
    }
    added.forEach(saved -> add(caller.tenantId(), saved));
    return added;
  }

  void add(UUID tenantId, SavedTestCase testCase) {
    tenantSession.inTransaction(tenantId, () -> testCaseRepository.save(tenantId, testCase));
  }
}
