package com.provena.studio.release.service;

import com.provena.platform.error.ConflictException;
import com.provena.platform.security.Caller;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.ToolDescription;
import com.provena.spec.design.DesignFacts;
import com.provena.spec.design.DesignProblem;
import com.provena.studio.agent.service.CheckDesignService;
import com.provena.studio.tenant.service.CompanyRulesService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Puts a design together with its tools and the rules of the company, as the run side needs it. */
@Service
public class FreezeDraftService {

  private final CheckDesignService checkDesignService;
  private final CompanyRulesService companyRulesService;

  public FreezeDraftService(
      CheckDesignService checkDesignService, CompanyRulesService companyRulesService) {
    this.checkDesignService = checkDesignService;
    this.companyRulesService = companyRulesService;
  }

  AgentBundle freeze(Caller caller, UUID agentId, int version, JsonNode design) {
    DesignFacts facts = checkDesignService.factsFor(caller, design);
    List<DesignProblem> problems = checkDesignService.check(design, facts);
    if (!problems.isEmpty()) {
      throw new ConflictException("not_ready", "Fix this first: " + problems.getFirst().message());
    }
    AgentSpec spec = CheckDesignService.read(design);
    List<ToolDescription> tools =
        spec.tools().stream().map(grant -> facts.tools().get(grant.name())).toList();
    String rules = companyRulesService.textFor(caller.tenantId());
    return new AgentBundle(agentId, version, spec, tools, rules);
  }
}
