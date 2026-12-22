package com.provena.studio.testing.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.contract.run.RunRecord;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.SpecJson;
import com.provena.studio.agent.client.StudioModelClient;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.testing.client.RunRecordClient;
import com.provena.studio.testing.model.SaveTestCase;
import com.provena.studio.testing.model.SavedTestCase;
import com.provena.studio.testing.repository.TestCaseRepository;
import com.provena.studio.testing.rules.TestDraftPrompt;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/** Keeps the test cases of an agent. */
@Service
public class TestCaseService {

  private static final int LONGEST_NAME = 60;

  private final TestCaseRepository testCaseRepository;
  private final BuildAgentService buildAgentService;
  private final TenantSession tenantSession;
  private final RunRecordClient runRecordClient;
  private final StudioModelClient studioModelClient;

  public TestCaseService(
      TestCaseRepository testCaseRepository,
      BuildAgentService buildAgentService,
      TenantSession tenantSession,
      RunRecordClient runRecordClient,
      StudioModelClient studioModelClient) {
    this.testCaseRepository = testCaseRepository;
    this.buildAgentService = buildAgentService;
    this.tenantSession = tenantSession;
    this.runRecordClient = runRecordClient;
    this.studioModelClient = studioModelClient;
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
    String line = run.input().strip().replaceAll("\\s+", " ");
    String name = "From a run: " + line.substring(0, Math.min(line.length(), LONGEST_NAME));
    TestCase.Expectation expects =
        new TestCase.Expectation(null, null, null, null, null, null, null);
    TestCase content =
        new TestCase(
            UUID.randomUUID(), name, run.input(), run.toolAnswers(), false, expects, false);
    SavedTestCase saved = new SavedTestCase(agentId, content, SavedTestCase.Origin.RUN, false);
    add(caller.tenantId(), saved);
    return saved;
  }

  public List<SavedTestCase> draft(Caller caller, UUID agentId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    JsonNode spec = buildAgentService.require(caller.tenantId(), agentId).draft();
    List<String> names = list(caller, agentId).stream().map(test -> test.content().name()).toList();
    List<ChatMessage> messages =
        List.of(
            new ChatMessage(
                ChatMessage.Role.SYSTEM, TestDraftPrompt.write(spec, names), List.of(), null),
            new ChatMessage(ChatMessage.Role.USER, "Draft the test cases now.", List.of(), null));
    CompletionResponse response = studioModelClient.ask(caller, messages, TestDraftPrompt.offer());
    if (response.toolRequests().isEmpty()) {
      throw new TryAgainLaterException("No test cases came back. Please try again", 1);
    }
    List<SavedTestCase> drafted = read(agentId, response.toolRequests().getFirst());
    drafted.forEach(testCase -> add(caller.tenantId(), testCase));
    return drafted;
  }

  private List<SavedTestCase> read(UUID agentId, ToolRequest answer) {
    try {
      return SpecJson.MAPPER.convertValue(answer.arguments(), DraftedCases.class).cases().stream()
          .filter(test -> test.name() != null && test.input() != null && test.expects() != null)
          .map(test -> SavedTestCase.withId(test, UUID.randomUUID()))
          .map(test -> new SavedTestCase(agentId, test, SavedTestCase.Origin.COPILOT, false))
          .toList();
    } catch (JacksonException | IllegalArgumentException unreadable) {
      throw new TryAgainLaterException("The drafted cases could not be read. Please try again", 1);
    }
  }

  private void add(UUID tenantId, SavedTestCase testCase) {
    tenantSession.inTransaction(tenantId, () -> testCaseRepository.save(tenantId, testCase));
  }

  private record DraftedCases(List<TestCase> cases) {}
}
