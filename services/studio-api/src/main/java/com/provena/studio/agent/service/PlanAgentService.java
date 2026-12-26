package com.provena.studio.agent.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.spec.SpecJson;
import com.provena.spec.SpecSchema;
import com.provena.spec.design.DesignFacts;
import com.provena.spec.design.DesignProblem;
import com.provena.studio.agent.client.StudioModelClient;
import com.provena.studio.agent.model.AgentPlan;
import com.provena.studio.agent.model.AgentView;
import com.provena.studio.agent.model.AskPlan;
import com.provena.studio.agent.model.PlannedAgent;
import com.provena.studio.agent.rules.PlanPrompt;
import com.provena.studio.agent.rules.PlanRules;
import com.provena.studio.testing.model.SavedTestCase;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Plans an agent from one wish: first questions if something is open, then a whole design. */
@Service
public class PlanAgentService {

  private static final int TRIES = 3;

  private final StudioModelClient studioModelClient;
  private final CheckDesignService checkDesignService;
  private final BuildAgentService buildAgentService;
  private final String schema;

  public PlanAgentService(
      StudioModelClient studioModelClient,
      CheckDesignService checkDesignService,
      BuildAgentService buildAgentService,
      @Value("classpath:/agent-spec.schema.json") Resource schema)
      throws IOException {
    this.studioModelClient = studioModelClient;
    this.checkDesignService = checkDesignService;
    this.buildAgentService = buildAgentService;
    this.schema = schema.getContentAsString(StandardCharsets.UTF_8);
  }

  /** A design with mistakes goes back to the model. The person sees what it could not solve. */
  public AgentPlan plan(Caller caller, AskPlan wish) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    DesignFacts facts = checkDesignService.factsFor(caller, SpecJson.MAPPER.createObjectNode());
    List<ChatMessage> messages = firstMessages(wish, facts);
    AgentPlan best = null;
    for (int attempt = 1; attempt <= TRIES; attempt++) {
      CompletionResponse response =
          studioModelClient.ask(caller, messages, PlanPrompt.offers(wish.replies().isEmpty()));
      if (response.toolRequests().isEmpty()) {
        messages.add(message(ChatMessage.Role.USER, "Use one of the tools, please."));
        continue;
      }
      ToolRequest answer = response.toolRequests().getFirst();
      Checked checked = check(answer, facts);
      best = checked.plan() == null ? best : checked.plan();
      if (checked.problems().isEmpty()) {
        return best;
      }
      messages.add(
          new ChatMessage(ChatMessage.Role.ASSISTANT, response.text(), List.of(answer), null));
      String problems = "Fix this and propose it again: " + String.join("; ", checked.problems());
      messages.add(new ChatMessage(ChatMessage.Role.TOOL, problems, List.of(), answer.id()));
    }
    if (best == null) {
      throw new TryAgainLaterException("No plan came back. Please say it in another way", 1);
    }
    return best;
  }

  /** The person read the tests and chose them, so they count at once. */
  public AgentView create(Caller caller, PlannedAgent planned) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    ObjectNode draft = PlanRules.draftFrom(planned.name(), planned.spec());
    if (!SpecSchema.problemsIn(draft).isEmpty()) {
      throw new InvalidRequestException("This plan is not a complete design. Please plan it again");
    }
    return buildAgentService.add(caller, draft, planned.tests(), SavedTestCase.Origin.COPILOT);
  }

  private List<ChatMessage> firstMessages(AskPlan wish, DesignFacts facts) {
    String answers =
        wish.replies().stream()
            .map(reply -> "\n" + reply.question() + "\nAnswer: " + reply.answer())
            .collect(Collectors.joining());
    List<ChatMessage> messages = new ArrayList<>();
    messages.add(message(ChatMessage.Role.SYSTEM, PlanPrompt.write(facts, schema)));
    messages.add(
        message(ChatMessage.Role.USER, wish.wish() + answers + PlanPrompt.keep(wish.before())));
    return messages;
  }

  private Checked check(ToolRequest answer, DesignFacts facts) {
    try {
      return PlanPrompt.ASK.equals(answer.name())
          ? new Checked(questionsIn(answer.arguments()), List.of())
          : checkDesign(answer.arguments(), facts);
    } catch (JacksonException | IllegalArgumentException unreadable) {
      return new Checked(null, List.of("It could not be read: " + unreadable.getMessage()));
    }
  }

  private Checked checkDesign(Map<String, Object> arguments, DesignFacts facts) {
    AgentPlan.Words words = SpecJson.MAPPER.convertValue(arguments, AgentPlan.Words.class);
    Drafted drafted = SpecJson.MAPPER.convertValue(arguments, Drafted.class);
    if (words.name() == null || drafted.spec() == null) {
      return new Checked(null, List.of("The name and the spec are missing"));
    }
    JsonNode draft = PlanRules.draftFrom(words.name(), drafted.spec());
    List<String> shape = SpecSchema.problemsIn(draft);
    if (!shape.isEmpty()) {
      return new Checked(null, shape);
    }
    List<DesignProblem> problems = checkDesignService.check(draft, facts);
    AgentPlan.Design design = new AgentPlan.Design(words, draft, usable(drafted.tests()), problems);
    return new Checked(
        new AgentPlan(List.of(), design), problems.stream().map(DesignProblem::message).toList());
  }

  private static AgentPlan questionsIn(Map<String, Object> arguments) {
    return new AgentPlan(SpecJson.MAPPER.convertValue(arguments, Asked.class).questions(), null);
  }

  private static List<TestCase> usable(@Nullable List<TestCase> tests) {
    return tests == null
        ? List.of()
        : tests.stream()
            .filter(test -> test.name() != null && test.input() != null && test.expects() != null)
            .toList();
  }

  private static ChatMessage message(ChatMessage.Role role, String text) {
    return new ChatMessage(role, text, List.of(), null);
  }

  private record Checked(@Nullable AgentPlan plan, List<String> problems) {}

  private record Asked(List<AgentPlan.Question> questions) {}

  private record Drafted(@Nullable JsonNode spec, @Nullable List<TestCase> tests) {}
}
