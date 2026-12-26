package com.provena.studio.release.service;

import com.provena.contract.evaluation.TestCase;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.ToolDescription;
import com.provena.spec.design.DesignFacts;
import com.provena.spec.design.DesignProblem;
import com.provena.studio.agent.model.Agent;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.agent.service.CheckDesignService;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.model.NewVersion;
import com.provena.studio.release.model.RunningEvaluation;
import com.provena.studio.release.repository.EvaluationWatchRepository;
import com.provena.studio.release.repository.VersionRepository;
import com.provena.studio.tenant.service.CompanyRulesService;
import com.provena.studio.testing.model.SavedTestCase;
import com.provena.studio.testing.repository.TestCaseRepository;
import com.provena.studio.testing.rules.SecurityCases;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Freezes a draft as a version and starts its tests. */
@Service
public class TestVersionService {

  private final BuildAgentService buildAgentService;
  private final CheckDesignService checkDesignService;
  private final CompanyRulesService companyRulesService;
  private final VersionRepository versionRepository;
  private final TestCaseRepository testCaseRepository;
  private final EvaluationWatchRepository evaluationWatchRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public TestVersionService(
      BuildAgentService buildAgentService,
      CheckDesignService checkDesignService,
      CompanyRulesService companyRulesService,
      VersionRepository versionRepository,
      TestCaseRepository testCaseRepository,
      EvaluationWatchRepository evaluationWatchRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.buildAgentService = buildAgentService;
    this.checkDesignService = checkDesignService;
    this.companyRulesService = companyRulesService;
    this.versionRepository = versionRepository;
    this.testCaseRepository = testCaseRepository;
    this.evaluationWatchRepository = evaluationWatchRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public AgentVersion create(Caller caller, UUID agentId, NewVersion request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    Agent agent = buildAgentService.require(caller.tenantId(), agentId);
    if (agent.revision() != request.revision()) {
      throw new ConflictException("draft_changed", "The draft has changed. Look at it again first");
    }
    return test(caller, agentId, agent.draft(), request.note());
  }

  /**
   * Tests a design that is kept outside the studio, or else the draft. The draft stays as it is.
   */
  public AgentVersion createFrom(
      Caller caller, UUID agentId, @Nullable JsonNode design, String note) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    JsonNode draft = buildAgentService.require(caller.tenantId(), agentId).draft();
    if (design != null && !draft.path("id").equals(design.path("id"))) {
      throw new InvalidRequestException(
          "The id of this design must stay " + draft.path("id").asString());
    }
    return test(caller, agentId, design == null ? draft : design, note);
  }

  private AgentVersion test(Caller caller, UUID agentId, JsonNode design, String note) {
    DesignFacts facts = checkDesignService.factsFor(caller, design);
    List<DesignProblem> problems = checkDesignService.check(design, facts);
    if (!problems.isEmpty()) {
      throw new ConflictException("not_ready", "Fix this first: " + problems.getFirst().message());
    }
    AgentSpec spec = CheckDesignService.read(design);
    List<ToolDescription> tools =
        spec.tools().stream().map(grant -> facts.tools().get(grant.name())).toList();
    String rules = companyRulesService.textFor(caller.tenantId());
    AgentBundle bundle = new AgentBundle(agentId, 0, spec, tools, rules);
    return tenantSession.inTransaction(caller.tenantId(), () -> save(caller, bundle, note));
  }

  /** The tests start a moment later, from the watch list. A crash in between loses nothing. */
  private AgentVersion save(Caller caller, AgentBundle draft, String note) {
    UUID tenantId = caller.tenantId();
    int number = versionRepository.nextNumber(tenantId, draft.agentId());
    AgentBundle bundle =
        new AgentBundle(draft.agentId(), number, draft.spec(), draft.tools(), draft.companyRules());
    List<TestCase> cases = casesFor(tenantId, bundle);
    AgentVersion version =
        new AgentVersion(
            bundle,
            AgentVersion.Status.TESTING,
            note,
            UUID.randomUUID(),
            cases,
            null,
            null,
            List.of(),
            caller.userId(),
            Instant.now());
    versionRepository.add(tenantId, version);
    evaluationWatchRepository.add(
        new RunningEvaluation(version.evaluationId(), tenantId, draft.agentId(), number));
    auditRepository.add(
        caller, "version.create", draft.agentId().toString(), Map.of("version", number));
    return version;
  }

  private List<TestCase> casesFor(UUID tenantId, AgentBundle bundle) {
    List<TestCase> cases = new ArrayList<>(SecurityCases.forAgent(bundle));
    testCaseRepository.findAll(tenantId, bundle.agentId()).stream()
        .filter(SavedTestCase::isConfirmed)
        .map(SavedTestCase::content)
        .forEach(cases::add);
    if (cases.isEmpty()) {
      throw new ConflictException("no_tests", "Confirm at least one test case first");
    }
    return cases;
  }

  public List<AgentVersion> list(Caller caller, UUID agentId) {
    buildAgentService.require(caller.tenantId(), agentId);
    return tenantSession.inTransaction(
        caller.tenantId(), () -> versionRepository.findAll(caller.tenantId(), agentId));
  }
}
