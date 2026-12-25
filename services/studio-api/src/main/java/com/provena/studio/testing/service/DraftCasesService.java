package com.provena.studio.testing.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.contract.knowledge.SearchAnswer.Passage;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.spec.SpecJson;
import com.provena.studio.agent.client.StudioModelClient;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.testing.client.KnowledgeSamplesClient;
import com.provena.studio.testing.model.SavedTestCase;
import com.provena.studio.testing.rules.TestDraftPrompt;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/** Lets a model draft test cases, from the design of the agent or from documents. */
@Service
public class DraftCasesService {

  private final TestCaseService testCaseService;
  private final BuildAgentService buildAgentService;
  private final StudioModelClient studioModelClient;
  private final KnowledgeSamplesClient knowledgeSamplesClient;

  public DraftCasesService(
      TestCaseService testCaseService,
      BuildAgentService buildAgentService,
      StudioModelClient studioModelClient,
      KnowledgeSamplesClient knowledgeSamplesClient) {
    this.testCaseService = testCaseService;
    this.buildAgentService = buildAgentService;
    this.studioModelClient = studioModelClient;
    this.knowledgeSamplesClient = knowledgeSamplesClient;
  }

  public List<SavedTestCase> draft(Caller caller, UUID agentId, @Nullable String collection) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    JsonNode spec = buildAgentService.require(caller.tenantId(), agentId).draft();
    List<String> names =
        testCaseService.list(caller, agentId).stream().map(test -> test.content().name()).toList();
    List<ChatMessage> messages =
        List.of(
            new ChatMessage(
                ChatMessage.Role.SYSTEM, TestDraftPrompt.write(spec, names), List.of(), null),
            new ChatMessage(ChatMessage.Role.USER, askFor(caller, collection), List.of(), null));
    CompletionResponse response = studioModelClient.ask(caller, messages, TestDraftPrompt.offer());
    if (response.toolRequests().isEmpty()) {
      throw new TryAgainLaterException("No test cases came back. Please try again", 1);
    }
    SavedTestCase.Origin origin =
        collection == null ? SavedTestCase.Origin.COPILOT : SavedTestCase.Origin.DOCUMENT;
    List<SavedTestCase> drafted = read(agentId, response.toolRequests().getFirst(), origin);
    drafted.forEach(testCase -> testCaseService.add(caller.tenantId(), testCase));
    return drafted;
  }

  private List<SavedTestCase> read(UUID agentId, ToolRequest answer, SavedTestCase.Origin origin) {
    try {
      return SpecJson.MAPPER.convertValue(answer.arguments(), DraftedCases.class).cases().stream()
          .filter(test -> test.name() != null && test.input() != null && test.expects() != null)
          .map(test -> SavedTestCase.withId(test, UUID.randomUUID()))
          .map(test -> new SavedTestCase(agentId, test, origin, false))
          .toList();
    } catch (JacksonException | IllegalArgumentException unreadable) {
      throw new TryAgainLaterException("The drafted cases could not be read. Please try again", 1);
    }
  }

  private String askFor(Caller caller, @Nullable String collection) {
    if (collection == null) {
      return "Draft the test cases now.";
    }
    List<Passage> passages = knowledgeSamplesClient.pick(caller, collection);
    if (passages.isEmpty()) {
      throw new ConflictException(
          "no_documents", "There is nothing to read in " + collection + " yet");
    }
    return TestDraftPrompt.askAbout(passages);
  }

  private record DraftedCases(List<TestCase> cases) {}
}
