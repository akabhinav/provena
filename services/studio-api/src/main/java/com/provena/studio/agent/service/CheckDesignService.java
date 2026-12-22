package com.provena.studio.agent.service;

import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.AgentSpec;
import com.provena.spec.SpecJson;
import com.provena.spec.SpecSchema;
import com.provena.spec.ToolDescription;
import com.provena.spec.design.DesignFacts;
import com.provena.spec.design.DesignProblem;
import com.provena.spec.design.DesignRules;
import com.provena.studio.agent.client.KnowledgeCatalogClient;
import com.provena.studio.agent.client.ToolCatalogClient;
import com.provena.studio.agent.model.Agent;
import com.provena.studio.agent.repository.AgentRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Finds the mistakes in a spec: first its shape, then its sense. */
@Service
public class CheckDesignService {

  private final AgentRepository agentRepository;
  private final TenantSession tenantSession;
  private final ToolCatalogClient toolCatalogClient;
  private final KnowledgeCatalogClient knowledgeCatalogClient;

  public CheckDesignService(
      AgentRepository agentRepository,
      TenantSession tenantSession,
      ToolCatalogClient toolCatalogClient,
      KnowledgeCatalogClient knowledgeCatalogClient) {
    this.agentRepository = agentRepository;
    this.tenantSession = tenantSession;
    this.toolCatalogClient = toolCatalogClient;
    this.knowledgeCatalogClient = knowledgeCatalogClient;
  }

  public List<DesignProblem> check(Caller caller, JsonNode spec) {
    return check(spec, factsFor(caller, spec));
  }

  public List<DesignProblem> check(JsonNode spec, DesignFacts facts) {
    List<DesignProblem> shape =
        SpecSchema.problemsIn(spec).stream()
            .map(problem -> DesignProblem.withoutFix("shape", problem, pathIn(problem)))
            .toList();
    return shape.isEmpty() ? DesignRules.check(read(spec), facts) : shape;
  }

  public DesignFacts factsFor(Caller caller, JsonNode spec) {
    Map<String, ToolDescription> tools =
        toolCatalogClient.tools(caller).stream()
            .collect(Collectors.toMap(ToolDescription::name, tool -> tool));
    return new DesignFacts(
        tools, knowledgeCatalogClient.collections(caller), otherAgents(caller, spec));
  }

  public static AgentSpec read(JsonNode spec) {
    return SpecJson.MAPPER.treeToValue(spec, AgentSpec.class);
  }

  /** A half-finished draft of another agent cannot be a team member yet, so it is left out. */
  private Map<String, AgentSpec> otherAgents(Caller caller, JsonNode spec) {
    List<Agent> agents =
        tenantSession.inTransaction(
            caller.tenantId(), () -> agentRepository.findAll(caller.tenantId()));
    return agents.stream()
        .filter(agent -> !agent.shortName().equals(spec.path("id").asString("")))
        .filter(agent -> SpecSchema.problemsIn(agent.draft()).isEmpty())
        .collect(Collectors.toMap(Agent::shortName, agent -> read(agent.draft())));
  }

  private String pathIn(String problem) {
    return problem.startsWith("/") ? problem.split(" ", 2)[0] : "";
  }
}
