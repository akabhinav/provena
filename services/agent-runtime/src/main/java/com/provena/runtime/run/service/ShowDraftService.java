package com.provena.runtime.run.service;

import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.live.model.LiveEvent;
import com.provena.runtime.run.client.ModelGatewayClient.DraftListener;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.rules.DraftRules;
import com.provena.runtime.run.rules.OutputRules;
import com.provena.spec.AgentSpec;
import java.time.Duration;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Shows an answer while the model writes it. The saved answer takes its place at the end. */
@Service
public class ShowDraftService {

  /** People read slower than models write, so many small pieces go out together. */
  private static final long PAUSE = Duration.ofMillis(80).toNanos();

  private final LiveEvents liveEvents;

  public ShowDraftService(LiveEvents liveEvents) {
    this.liveEvents = liveEvents;
  }

  /** A repeated step starts again too, so nobody sees the same words twice. */
  DraftListener open(ModelAsk ask, AgentSpec spec) {
    Draft draft = new Draft(ask.plan().runId(), ask.stepKey(), spec);
    draft.onStartAgain();
    return draft;
  }

  private final class Draft implements DraftListener {
    private final UUID runId;
    private final String key;
    private final AgentSpec spec;
    private final StringBuilder waiting = new StringBuilder();
    private long shownAt;

    Draft(UUID runId, String key, AgentSpec spec) {
      this.runId = runId;
      this.key = key;
      this.spec = spec;
    }

    @Override
    public void onText(String piece) {
      waiting.append(piece);
      int ready = DraftRules.readyIn(spec, waiting);
      if (ready > 0 && System.nanoTime() - shownAt >= PAUSE) {
        publish("more", OutputRules.clean(spec, waiting.substring(0, ready)));
        waiting.delete(0, ready);
        shownAt = System.nanoTime();
      }
    }

    @Override
    public void onStartAgain() {
      waiting.setLength(0);
      publish("again", null);
    }

    private void publish(String status, @Nullable String text) {
      liveEvents.publish(
          runId, new LiveEvent(LiveEvent.Type.DRAFT, key, "Writing the answer", status, text));
    }
  }
}
