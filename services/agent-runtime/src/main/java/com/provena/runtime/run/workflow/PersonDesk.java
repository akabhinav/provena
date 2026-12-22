package com.provena.runtime.run.workflow;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.tool.ToolOutcome;
import com.provena.runtime.approval.model.AskPerson;
import com.provena.runtime.approval.model.PersonDecision;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Waits for a person. It reminds them, tells somebody else after a day, and gives up in the end.
 */
final class PersonDesk {

  private static final Duration UNTIL_REMINDER = Duration.ofHours(4);
  private static final Duration UNTIL_ESCALATION = Duration.ofHours(20);
  private static final Duration UNTIL_EXPIRY = Duration.ofDays(2);
  // Money may have moved, so an open question about it stays open much longer.
  private static final Duration UNTIL_CHECK_EXPIRY = Duration.ofDays(30);

  private final RunActivities records;
  private final Map<UUID, PersonDecision> decisions = new HashMap<>();
  private @Nullable String stopReason;
  private long waitedMillis;
  private int openQuestions;
  private long waitingSince;

  PersonDesk(RunActivities records) {
    this.records = records;
  }

  void receive(PersonDecision decision) {
    decisions.putIfAbsent(decision.approvalId(), decision);
  }

  void stop(String reason) {
    stopReason = reason;
  }

  @Nullable String stopReason() {
    return stopReason;
  }

  long waitedMillis() {
    return waitedMillis;
  }

  PersonDecision ask(AskPerson question) {
    if (openQuestions++ == 0) {
      waitingSince = Workflow.currentTimeMillis();
    }
    try {
      return waitFor(question, records.askPerson(question));
    } finally {
      // Questions at the same time count once, or the run would get time that did not pass.
      if (--openQuestions == 0) {
        waitedMillis += Workflow.currentTimeMillis() - waitingSince;
      }
    }
  }

  static String explain(PersonDecision decision) {
    String what =
        decision.verdict() == ApprovalVerdict.EXPIRED
            ? "Nobody decided about this in time, so it was not done"
            : "A person said no, so this was not done";
    return decision.comment() == null ? what : what + ". They wrote: " + decision.comment();
  }

  private PersonDecision waitFor(AskPerson question, UUID approvalId) {
    if (isDecidedWithin(UNTIL_REMINDER, approvalId)) {
      return result(question, approvalId);
    }
    records.remind(question.plan(), approvalId, false);
    if (isDecidedWithin(UNTIL_ESCALATION, approvalId)) {
      return result(question, approvalId);
    }
    records.remind(question.plan(), approvalId, true);
    boolean isCheck = question.step().status() == ToolOutcome.Status.NEEDS_CHECK;
    isDecidedWithin(isCheck ? UNTIL_CHECK_EXPIRY : UNTIL_EXPIRY, approvalId);
    return result(question, approvalId);
  }

  private boolean isDecidedWithin(Duration time, UUID approvalId) {
    return Workflow.await(time, () -> stopReason != null || decisions.containsKey(approvalId));
  }

  private PersonDecision result(AskPerson question, UUID approvalId) {
    PersonDecision decision = decisions.get(approvalId);
    return decision == null ? records.expire(question.plan(), approvalId) : decision;
  }
}
