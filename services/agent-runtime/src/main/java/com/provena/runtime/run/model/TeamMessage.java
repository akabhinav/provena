package com.provena.runtime.run.model;

import com.provena.platform.storage.ContentRef;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One message between two agents of a case. The runs show who said it during which work, and where
 * the answer was made.
 */
public record TeamMessage(
    UUID messageId,
    UUID caseRunId,
    Kind kind,
    String from,
    String to,
    UUID fromRunId,
    @Nullable UUID toRunId,
    ContentRef text,
    @Nullable ContentRef answer,
    Status status,
    Instant sentAt,
    @Nullable Instant answeredAt) {

  /** What the sender wants: work, an answer, or only to tell something. */
  public enum Kind {
    TASK,
    QUESTION,
    NOTE
  }

  /** A note is open until its reader has seen it. The other kinds are open until the answer. */
  public enum Status {
    OPEN,
    READ,
    ANSWERED,
    FAILED
  }

  /** The case says what kind of message this is and who sends it, and the call says to whom. */
  public static TeamMessage open(ToolAsk ask, TeamCase teamCase, ContentRef text) {
    return new TeamMessage(
        ask.messageId(),
        teamCase.runId(),
        teamCase.kind(),
        teamCase.from(),
        ask.partner(),
        ask.plan().runId(),
        teamCase.kind() == Kind.NOTE ? null : ask.messageId(),
        text,
        null,
        Status.OPEN,
        Instant.now(),
        null);
  }
}
