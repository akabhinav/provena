package com.provena.models.completion.service;

import com.provena.models.completion.model.LockedKey;
import com.provena.models.completion.model.ModelRoute;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.models.completion.model.NewOwnKey;
import com.provena.models.completion.model.OwnKeyOffer;
import com.provena.models.completion.repository.OwnKeyRepository;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.ModelTier;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Lets a company use its own keys for model providers. A key is tried before it is saved. */
@Service
public class OwnKeyService {

  private final OwnKeyRepository ownKeyRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;
  private final AskProviderService askProviderService;
  private final ModelSettings settings;

  public OwnKeyService(
      OwnKeyRepository ownKeyRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      SecretBox secretBox,
      AskProviderService askProviderService,
      ModelSettings settings) {
    this.ownKeyRepository = ownKeyRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
    this.askProviderService = askProviderService;
    this.settings = settings;
  }

  public List<OwnKeyOffer> offers(Caller caller) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    Map<String, LockedKey> saved = savedKeys(caller.tenantId());
    return settings.providers().entrySet().stream()
        .filter(provider -> provider.getValue().takesOwnKeys())
        .map(provider ->
            toOffer(provider.getKey(), provider.getValue(), saved.get(provider.getKey())))
        .toList();
  }

  public void save(Caller caller, String provider, NewOwnKey key) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    ProviderSettings known = settings.providers().get(provider);
    if (known == null || !known.takesOwnKeys()) {
      throw new NotFoundException("Provena does not take keys for " + provider);
    }
    tryOut(provider, known.withKey(key.key()));
    UUID tenantId = caller.tenantId();
    byte[] locked = secretBox.lockText(tenantId, key.key());
    tenantSession.inTransaction(
        tenantId,
        () -> {
          ownKeyRepository.save(
              tenantId, new LockedKey(provider, locked, key.ending(), Instant.now()));
          auditRepository.add(caller, "own_key.save", "provider:" + provider, Map.of());
        });
  }

  public void remove(Caller caller, String provider) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    tenantSession.inTransaction(
        tenantId,
        () -> {
          ownKeyRepository.delete(tenantId, provider);
          auditRepository.add(caller, "own_key.remove", "provider:" + provider, Map.of());
        });
  }

  /** The models that this company reaches with its own keys, in the order of the catalog. */
  public List<ModelRoute> routesOf(UUID tenantId) {
    Map<String, LockedKey> saved = savedKeys(tenantId);
    if (saved.isEmpty()) {
      return List.of();
    }
    return settings.catalog().stream()
        .filter(model -> !model.id().isBlank() && saved.containsKey(model.provider()))
        .filter(model -> settings.providers().get(model.provider()).takesOwnKeys())
        .map(model -> toRoute(tenantId, model, saved.get(model.provider())))
        .toList();
  }

  private ModelRoute toRoute(UUID tenantId, CatalogModel model, LockedKey key) {
    ProviderSettings provider = settings.providers().get(model.provider());
    // A new key gets a new line, so the failures of the old one are forgotten.
    String line = "%s:%s:%s".formatted(model.provider(), tenantId, key.addedAt().toEpochMilli());
    String opened = secretBox.unlockText(tenantId, key.locked());
    return new ModelRoute(model, provider.withKey(opened), line, true);
  }

  private Map<String, LockedKey> savedKeys(UUID tenantId) {
    return tenantSession.inTransaction(tenantId, () -> ownKeyRepository.findAll(tenantId)).stream()
        .collect(Collectors.toMap(LockedKey::provider, key -> key));
  }

  private OwnKeyOffer toOffer(String provider, ProviderSettings known, @Nullable LockedKey saved) {
    Map<ModelTier, String> models = new EnumMap<>(ModelTier.class);
    settings.modelsOf(provider).forEach(model -> models.putIfAbsent(model.tier(), model.id()));
    return new OwnKeyOffer(
        provider,
        known.title(),
        models,
        saved == null ? null : saved.ending(),
        saved == null ? null : saved.addedAt());
  }

  /** The smallest model is enough to see whether the provider knows the key. */
  private void tryOut(String provider, ProviderSettings withKey) {
    CatalogModel smallest =
        settings.modelsOf(provider).stream()
            .min(Comparator.comparing(CatalogModel::tier))
            .orElseThrow(() -> new NotFoundException("No model is set up for " + provider));
    askProviderService
        .problemWith(new ModelRoute(smallest, withKey, "trial", true))
        .ifPresent(problem -> {
          throw new InvalidRequestException(
              "This key does not work for %s. %s".formatted(withKey.title(), problem));
        });
  }
}
