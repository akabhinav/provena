package com.provena.runtime.run.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.storage.ObjectStore;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.memory.service.RememberService;
import com.provena.runtime.run.TestAgents;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.RunMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** What an agent has read must follow it into the next turn of a conversation. */
class PrepareRunServiceTest {

  private static final Caller CALLER = new Caller(UUID.randomUUID(), "user", "User", Set.of());
  private static final AgentSpec SPEC = TestAgents.spec(AgentType.ASSISTANT, List.of(), null);

  private final RunContentService content = new RunContentService(new MemoryStore());
  private final RunRepository runs = mock(RunRepository.class);
  private final TenantSession session = mock(TenantSession.class);

  @Test
  void aTrickInAnEarlierTurnStillCountsInTheNextOne() {
    assertThat(prepareAfter(true).hasOutsideText()).isTrue();
    assertThat(prepareAfter(false).hasOutsideText()).isFalse();
  }

  private RunSetup prepareAfter(boolean hasReadOutsideText) {
    UUID conversation = UUID.randomUUID();
    RunPlan before = plan(conversation);
    ContentRef answer = content.saveText(before, "answer", "Done");
    RunRow turn = mock(RunRow.class);
    when(turn.runId()).thenReturn(before.runId());
    when(turn.input()).thenReturn(before.input());
    when(turn.answer()).thenReturn(hasReadOutsideText ? answer.asOutsideText() : answer);
    when(runs.findTurns(any(), any(), anyInt())).thenReturn(List.of(turn));
    when(session.inTransaction(any(), any(Supplier.class)))
        .thenAnswer(call -> ((Supplier<?>) call.getArgument(1)).get());
    FindAgentService agents = mock(FindAgentService.class);
    when(agents.bundleOf(any())).thenReturn(TestAgents.bundle(before.agentId(), SPEC));
    return new PrepareRunService(
            agents,
            content,
            mock(TeamTalkService.class),
            mock(RememberService.class),
            runs,
            session,
            mock(LiveEvents.class))
        .prepare(plan(conversation));
  }

  private RunPlan plan(UUID conversation) {
    UUID runId = UUID.randomUUID();
    return new RunPlan(
        CALLER,
        runId,
        UUID.randomUUID(),
        1,
        RunMode.LIVE,
        true,
        content.saveInput(CALLER.tenantId(), runId, "Hello", false),
        RunBudget.from(SPEC.limits()),
        conversation,
        null,
        null,
        null,
        null);
  }

  private static final class MemoryStore implements ObjectStore {
    private final Map<String, byte[]> saved = new ConcurrentHashMap<>();

    @Override
    public void deleteAll(String start) {
      saved.keySet().removeIf(key -> key.startsWith(start));
    }

    @Override
    public void put(String key, byte[] bytes) {
      saved.put(key, bytes);
    }

    @Override
    public Optional<byte[]> get(String key) {
      return Optional.ofNullable(saved.get(key));
    }
  }
}
