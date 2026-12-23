package com.provena.runtime.memory.service;

import com.provena.platform.secret.SecretBox;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.memory.model.AgentMemory;
import com.provena.runtime.memory.model.MemoryView;
import com.provena.runtime.memory.model.Reader;
import com.provena.runtime.memory.repository.MemoryRepository;
import com.provena.runtime.memory.rules.MemoryRules;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Locks memories before they are stored, and opens them for those who may read them. */
@Service
public class MemoryStore {

  private final MemoryRepository memoryRepository;
  private final TenantSession tenantSession;
  private final SecretBox secretBox;

  public MemoryStore(
      MemoryRepository memoryRepository, TenantSession tenantSession, SecretBox secretBox) {
    this.memoryRepository = memoryRepository;
    this.tenantSession = tenantSession;
    this.secretBox = secretBox;
  }

  public byte[] lock(UUID tenantId, String text) {
    return secretBox.lockText(tenantId, text);
  }

  public List<MemoryView> readFor(Reader reader) {
    return tenantSession
        .inTransaction(reader.tenantId(), () -> memoryRepository.findFor(reader))
        .stream()
        .map(memory -> open(reader.tenantId(), memory))
        .toList();
  }

  public Optional<AgentMemory> find(UUID tenantId, UUID memoryId) {
    return tenantSession.inTransaction(tenantId, () -> memoryRepository.find(tenantId, memoryId));
  }

  /** Saves it if there is room. Returns false if the agent already keeps as much as it may. */
  public boolean save(UUID tenantId, AgentMemory memory) {
    return tenantSession.inTransaction(
        tenantId,
        () -> {
          memoryRepository.tidyUp(tenantId, memory.agentId(), MemoryRules.MOST_CASES);
          boolean hasRoom =
              memoryRepository.countKept(tenantId, memory.agentId()) < MemoryRules.MOST_KEPT;
          if (hasRoom) {
            memoryRepository.save(tenantId, memory);
          }
          return hasRoom;
        });
  }

  public MemoryView open(UUID tenantId, AgentMemory memory) {
    return MemoryView.of(memory, secretBox.unlockText(tenantId, memory.lockedText()));
  }
}
