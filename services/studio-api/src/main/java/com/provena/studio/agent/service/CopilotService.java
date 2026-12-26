package com.provena.studio.agent.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.ToolRequest;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.spec.InvalidSpecChangeException;
import com.provena.spec.SpecChange;
import com.provena.spec.SpecEditor;
import com.provena.spec.SpecJson;
import com.provena.spec.SpecSchema;
import com.provena.spec.design.DesignFacts;
import com.provena.studio.agent.client.StudioModelClient;
import com.provena.studio.agent.model.AskCopilot;
import com.provena.studio.agent.model.CopilotAnswer;
import com.provena.studio.agent.rules.CopilotPrompt;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/**
 * Turns a wish in plain words into proposed edits. The edits are checked before a person sees them.
 */
@Service
public class CopilotService {

  private static final int TRIES = 2;

  private final StudioModelClient studioModelClient;
  private final CheckDesignService checkDesignService;
  private final String schema;

  public CopilotService(
      StudioModelClient studioModelClient,
      CheckDesignService checkDesignService,
      @Value("classpath:/agent-spec.schema.json") Resource schema)
      throws IOException {
    this.studioModelClient = studioModelClient;
    this.checkDesignService = checkDesignService;
    this.schema = schema.getContentAsString(StandardCharsets.UTF_8);
  }

  public CopilotAnswer ask(Caller caller, AskCopilot question) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    DesignFacts facts = checkDesignService.factsFor(caller, question.spec());
    List<ChatMessage> messages = firstMessages(question, facts);
    for (int attempt = 1; attempt <= TRIES; attempt++) {
      CompletionResponse response = studioModelClient.ask(caller, messages, CopilotPrompt.offer());
      if (response.toolRequests().isEmpty()) {
        String reply = response.text() == null ? "I have no proposal for this." : response.text();
        return new CopilotAnswer(reply, List.of(), null, List.of());
      }
      ToolRequest proposal = response.toolRequests().getFirst();
      try {
        return check(question.spec(), proposal, facts);
      } catch (InvalidSpecChangeException | JacksonException wrong) {
        messages.add(
            new ChatMessage(ChatMessage.Role.ASSISTANT, response.text(), List.of(proposal), null));
        messages.add(
            new ChatMessage(
                ChatMessage.Role.TOOL,
                "These edits do not work: " + wrong.getMessage(),
                List.of(),
                proposal.id()));
      }
    }
    return new CopilotAnswer(
        "I could not turn this into working edits. Please say it in another way, or change it by hand.",
        List.of(),
        null,
        List.of());
  }

  private List<ChatMessage> firstMessages(AskCopilot question, DesignFacts facts) {
    List<ChatMessage> messages = new ArrayList<>();
    String system = CopilotPrompt.write(question.spec(), facts, schema);
    messages.add(new ChatMessage(ChatMessage.Role.SYSTEM, system, List.of(), null));
    for (AskCopilot.Turn turn : question.earlier()) {
      ChatMessage.Role role = turn.isPerson() ? ChatMessage.Role.USER : ChatMessage.Role.ASSISTANT;
      messages.add(new ChatMessage(role, turn.text(), List.of(), null));
    }
    String wish =
        question.wentWrong().isEmpty()
            ? question.message()
            : CopilotPrompt.askToFix(question.message(), question.wentWrong());
    messages.add(new ChatMessage(ChatMessage.Role.USER, wish, List.of(), null));
    return messages;
  }

  private CopilotAnswer check(JsonNode spec, ToolRequest proposal, DesignFacts facts) {
    Proposal read = SpecJson.MAPPER.convertValue(proposal.arguments(), Proposal.class);
    JsonNode edited = SpecEditor.apply(spec, read.changes());
    List<String> shape = SpecSchema.problemsIn(edited);
    if (!shape.isEmpty()) {
      throw new InvalidSpecChangeException(String.join("; ", shape));
    }
    return new CopilotAnswer(
        read.explanation(), read.changes(), edited, checkDesignService.check(edited, facts));
  }

  private record Proposal(String explanation, List<SpecChange> changes) {}
}
