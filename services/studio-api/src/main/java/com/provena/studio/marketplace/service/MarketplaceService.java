package com.provena.studio.marketplace.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.signing.SignatureCheck;
import com.provena.platform.signing.TextSigner;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.AgentBundle;
import com.provena.spec.SpecJson;
import com.provena.studio.agent.model.AgentView;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.marketplace.model.AgentPackage;
import com.provena.studio.marketplace.model.PackageContent;
import com.provena.studio.marketplace.model.PackageView;
import com.provena.studio.marketplace.model.ReviewPackage;
import com.provena.studio.marketplace.model.SharePackage;
import com.provena.studio.marketplace.repository.PackageRepository;
import com.provena.studio.marketplace.rules.PackageRules;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.repository.VersionRepository;
import com.provena.studio.tenant.repository.TenantRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shares agents between companies. An installed agent is a copy that belongs to its new company.
 */
@Service
public class MarketplaceService {

  /** Our own staff. No customer can have this role. */
  public static final String OPERATOR = "operator";

  private static final String PURPOSE = "package";

  private final PackageRepository packageRepository;
  private final VersionRepository versionRepository;
  private final TenantRepository tenantRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final BuildAgentService buildAgentService;
  private final TextSigner textSigner;
  private final SignatureCheck signatureCheck;

  public MarketplaceService(
      PackageRepository packageRepository,
      VersionRepository versionRepository,
      TenantRepository tenantRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      BuildAgentService buildAgentService,
      TextSigner textSigner,
      SignatureCheck signatureCheck) {
    this.packageRepository = packageRepository;
    this.versionRepository = versionRepository;
    this.tenantRepository = tenantRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.buildAgentService = buildAgentService;
    this.textSigner = textSigner;
    this.signatureCheck = signatureCheck;
  }

  public List<PackageView> list(Caller caller) {
    return packageRepository.findAll().stream()
        .filter(shared -> mayRead(caller, shared))
        .map(shared -> view(caller, shared))
        .toList();
  }

  @Transactional
  public PackageView share(Caller caller, SharePackage request) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    tenantSession.open(tenantId);
    AgentVersion version =
        versionRepository
            .find(tenantId, request.agentId(), request.version())
            .filter(found -> found.status() == AgentVersion.Status.PUBLISHED)
            .orElseThrow(() -> new NotFoundException("A published version"));
    AgentPackage shared = pack(caller.tenantId(), version.bundle(), request.summary());
    try {
      packageRepository.add(shared);
    } catch (DuplicateKeyException exists) {
      throw new ConflictException("already_shared", "This version is already shared");
    }
    auditRepository.add(
        caller,
        "package.share",
        shared.packageId().toString(),
        Map.of("agentId", request.agentId()));
    return view(caller, shared);
  }

  private AgentPackage pack(UUID tenantId, AgentBundle bundle, String summary) {
    // Tests can hold real data of the company, so they stay at home.
    PackageContent content = new PackageContent(bundle.spec(), bundle.tools(), List.of());
    return new AgentPackage(
        UUID.randomUUID(),
        tenantId,
        tenantRepository.findName(tenantId).orElse("A Provena customer"),
        bundle.spec().id(),
        bundle.version(),
        summary,
        textSigner.sign(PURPOSE, SpecJson.write(content)),
        AgentPackage.Status.IN_REVIEW,
        0,
        Instant.now());
  }

  public AgentView install(Caller caller, UUID packageId) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    AgentPackage shared = require(packageId);
    if (shared.status() != AgentPackage.Status.LISTED) {
      throw new NotFoundException("The package");
    }
    signatureCheck.requireValid(PURPOSE, shared.signed());
    PackageContent content = read(shared);
    AgentView installed =
        buildAgentService.add(caller, PackageRules.firstDraft(content), content.tests());
    packageRepository.countInstall(packageId);
    return installed;
  }

  public void review(Caller caller, UUID packageId, ReviewPackage decision) {
    RoleRules.requireAny(caller, OPERATOR);
    require(packageId);
    packageRepository.setStatus(packageId, decision.status());
  }

  private AgentPackage require(UUID packageId) {
    return packageRepository
        .find(packageId)
        .orElseThrow(() -> new NotFoundException("The package"));
  }

  private boolean mayRead(Caller caller, AgentPackage shared) {
    return shared.status() == AgentPackage.Status.LISTED
        || shared.publisherTenant().equals(caller.tenantId())
        || caller.hasRole(OPERATOR);
  }

  private PackageView view(Caller caller, AgentPackage shared) {
    PackageContent content = read(shared);
    return new PackageView(
        shared.packageId(),
        shared.publisherName(),
        content.spec().name(),
        shared.version(),
        shared.summary(),
        shared.status(),
        shared.installs(),
        PackageRules.permissions(content),
        shared.publisherTenant().equals(caller.tenantId()));
  }

  private PackageContent read(AgentPackage shared) {
    return SpecJson.read(shared.signed().text(), PackageContent.class);
  }
}
