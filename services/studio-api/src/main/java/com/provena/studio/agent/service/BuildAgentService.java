package com.provena.studio.agent.service;

import com.provena.contract.evaluation.TestCase;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.spec.AgentType;
import com.provena.studio.agent.model.Agent;
import com.provena.studio.agent.model.AgentSummary;
import com.provena.studio.agent.model.AgentView;
import com.provena.studio.agent.model.NewAgent;
import com.provena.studio.agent.model.SaveDraft;
import com.provena.studio.agent.model.Template;
import com.provena.studio.agent.repository.AgentRepository;
import com.provena.studio.agent.rules.NewDraftRules;
import com.provena.studio.release.repository.LiveAgentRepository;
import com.provena.studio.testing.model.SavedTestCase;
import com.provena.studio.testing.repository.TestCaseRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Creates agents and saves their drafts. */
@Service
public class BuildAgentService {

  private final AgentRepository agentRepository;
  private final LiveAgentRepository liveAgentRepository;
  private final TestCaseRepository testCaseRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final TemplateService templateService;
  private final CheckDesignService checkDesignService;

  public BuildAgentService(
      AgentRepository agentRepository,
      LiveAgentRepository liveAgentRepository,
      TestCaseRepository testCaseRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      TemplateService templateService,
      CheckDesignService checkDesignService) {
    this.agentRepository = agentRepository;
    this.liveAgentRepository = liveAgentRepository;
    this.testCaseRepository = testCaseRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.templateService = templateService;
    this.checkDesignService = checkDesignService;
  }

  public AgentView create(Caller caller, NewAgent request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    if (request.templateId() == null) {
      AgentType type = request.type() == null ? AgentType.TASK : request.type();
      return add(caller, NewDraftRules.firstDraft(request.name(), type), List.of());
    }
    Template template = templateService.require(request.templateId());
    ObjectNode draft = (ObjectNode) template.spec().deepCopy();
    draft.put("name", request.name());
    return add(caller, draft, template.tests());
  }

  /** Also used when a company installs a package. The copy belongs to that company from then on. */
  public AgentView add(Caller caller, JsonNode firstDraft, List<TestCase> tests) {
    return add(caller, firstDraft, tests, SavedTestCase.Origin.TEMPLATE);
  }

  AgentView add(
      Caller caller, JsonNode firstDraft, List<TestCase> tests, SavedTestCase.Origin origin) {
    UUID tenantId = caller.tenantId();
    UUID agentId = UUID.randomUUID();
    tenantSession.inTransaction(
        tenantId,
        () -> {
          ObjectNode draft = (ObjectNode) firstDraft.deepCopy();
          String shortName = freeShortName(tenantId, draft.path("id").asString("agent"));
          draft.put("id", shortName);
          Agent agent = new Agent(agentId, shortName, draft, 1, caller.userId(), Instant.now());
          agentRepository.add(tenantId, agent);
          tests.stream()
              .map(test -> SavedTestCase.confirmed(agentId, test, origin))
              .forEach(test -> testCaseRepository.save(tenantId, test));
          auditRepository.add(
              caller, "agent.create", agentId.toString(), Map.of("shortName", shortName));
        });
    return read(caller, agentId);
  }

  public AgentView read(Caller caller, UUID agentId) {
    UUID tenantId = caller.tenantId();
    Agent agent = require(tenantId, agentId);
    Deployment deployment =
        tenantSession
            .inTransaction(tenantId, () -> liveAgentRepository.find(tenantId, agentId))
            .orElse(null);
    return new AgentView(
        agentId,
        agent.revision(),
        agent.draft(),
        checkDesignService.check(caller, agent.draft()),
        deployment,
        agent.updatedAt());
  }

  public AgentView save(Caller caller, UUID agentId, SaveDraft request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    if (!request.spec().path("id").asString("").matches("[a-z][a-z0-9-]{1,62}")) {
      throw new InvalidRequestException("The short name may have small letters, digits and dashes");
    }
    UUID tenantId = caller.tenantId();
    require(tenantId, agentId);
    boolean isSaved;
    try {
      isSaved =
          tenantSession.inTransaction(
              tenantId, () -> agentRepository.saveDraft(tenantId, agentId, request));
    } catch (DuplicateKeyException taken) {
      throw new ConflictException("name_taken", "Another agent already has this short name");
    }
    if (!isSaved) {
      throw new ConflictException(
          "draft_changed", "Somebody else changed this agent. Load it again first");
    }
    return read(caller, agentId);
  }

  public List<AgentSummary> list(Caller caller) {
    UUID tenantId = caller.tenantId();
    return tenantSession.inTransaction(
        tenantId,
        () -> {
          Map<UUID, Deployment> live =
              liveAgentRepository.findAll(tenantId).stream()
                  .collect(Collectors.toMap(Deployment::agentId, deployment -> deployment));
          return agentRepository.findAll(tenantId).stream()
              .map(agent -> summary(agent, live.get(agent.agentId())))
              .toList();
        });
  }

  public Agent require(UUID tenantId, UUID agentId) {
    return tenantSession
        .inTransaction(tenantId, () -> agentRepository.find(tenantId, agentId))
        .orElseThrow(() -> new NotFoundException("The agent"));
  }

  private AgentSummary summary(Agent agent, @Nullable Deployment live) {
    return new AgentSummary(
        agent.agentId(),
        agent.shortName(),
        agent.draft().path("name").asString(agent.shortName()),
        agent.draft().path("type").asString("task"),
        agent.updatedAt(),
        live == null ? null : live.liveVersion(),
        live == null ? null : live.mode(),
        live != null && live.isPaused());
  }

  private String freeShortName(UUID tenantId, String wanted) {
    String name = wanted;
    for (int number = 2; agentRepository.hasShortName(tenantId, name); number++) {
      name = wanted + "-" + number;
    }
    return name;
  }
}
