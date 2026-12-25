package com.provena.tools.call.service;

import com.provena.contract.tool.ToolCallRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.spec.RunMode;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.client.AppLookup;
import com.provena.tools.call.client.AppLookup.Answer;
import com.provena.tools.call.client.AppResult;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.model.SavedToolCall;
import com.provena.tools.call.rules.EarlierTryRules;
import com.provena.tools.call.service.ClaimService.DailyLimitReachedException;
import com.provena.tools.call.service.PrepareCallService.Preparation;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Performs an action in a business app: allowed, within limits, and never twice. */
@Service
public class ToolCallService {

  private final PrepareCallService prepareCallService;
  private final DecideCallService decideCallService;
  private final ClaimService claimService;
  private final AppCallService appCallService;

  public ToolCallService(
      PrepareCallService prepareCallService,
      DecideCallService decideCallService,
      ClaimService claimService,
      AppCallService appCallService) {
    this.prepareCallService = prepareCallService;
    this.decideCallService = decideCallService;
    this.claimService = claimService;
    this.appCallService = appCallService;
  }

  public ToolOutcome call(Caller caller, ToolCallRequest request) {
    Preparation preparation = prepareCallService.prepare(caller, request);
    if (preparation.call() == null) {
      return ToolOutcome.refused(preparation.refusal());
    }
    PreparedCall call = preparation.call();
    if (call.mode() == RunMode.TEST) {
      return decideCallService.decide(call).orElseGet(() -> preparedAnswer(call));
    }
    if (call.tool().risk() == ToolRisk.READ) {
      return decideCallService
          .decide(call)
          .orElseGet(() -> toOutcome(call, appCallService.send(call)));
    }
    if (call.mode() == RunMode.TRIAL) {
      return decideCallService.decideInTrial(call);
    }
    Optional<SavedToolCall> earlierCall = claimService.findEarlier(call);
    return earlierCall.isPresent() ? finishEarlierCall(call, earlierCall.get()) : write(call);
  }

  private ToolOutcome write(PreparedCall call) {
    Optional<ToolOutcome> stopped = decideCallService.decide(call);
    if (stopped.isPresent()) {
      return stopped.get();
    }
    appCallService.requireAvailable(call);
    boolean isApproved = decideCallService.isApprovedByPerson(call);
    try {
      // This commits before we contact the app. After a crash, the saved row tells us to check.
      return switch (claimService.claim(call, isApproved)) {
        case CLAIMED -> sendToApp(call);
        case CLAIMED_BY_ANOTHER_WORKER ->
            throw new TryAgainLaterException("This action is already running", 5);
      };
    } catch (DailyLimitReachedException limitReached) {
      return decideCallService.askAboutDailyLimit(call);
    }
  }

  private ToolOutcome finishEarlierCall(PreparedCall call, SavedToolCall earlier) {
    if (!earlier.fingerprint().equals(call.fingerprint(Map.of()))) {
      throw new ConflictException("call_id_reused", "This call ID belongs to another action");
    }
    if (earlier.status() == SavedToolCall.Status.FINISHED) {
      return earlier.outcome();
    }
    if (earlier.status() == SavedToolCall.Status.CHECK) {
      return finishCheckedCall(call, earlier);
    }
    AppLookup lookup = appCallService.lookUp(call);
    if (lookup.answer() == Answer.FOUND) {
      return save(call, toOutcome(call, lookup.result()));
    }
    // Until its time limit has passed, the first try may still be on its way to the app.
    int secondsLeft = EarlierTryRules.secondsUntilOver(earlier.sentAt(), Instant.now());
    if (secondsLeft > 0) {
      throw new TryAgainLaterException("The first try may still be on its way", secondsLeft);
    }
    return lookup.answer() == Answer.NEVER_HAPPENED
        ? sendAgain(call, earlier)
        : askPersonToCheck(call, earlier);
  }

  private ToolOutcome finishCheckedCall(PreparedCall call, SavedToolCall earlier) {
    return switch (decideCallService.checkedByPerson(call, earlier)) {
      case HAPPENED -> save(call, ToolOutcome.finished(Map.of("confirmed_by", "a person"), false));
      case NEVER_HAPPENED -> sendAgain(call, earlier);
      default -> askPersonToCheck(call, earlier);
    };
  }

  private ToolOutcome sendAgain(PreparedCall call, SavedToolCall earlier) {
    if (!claimService.claimAgain(call, earlier)) {
      throw new TryAgainLaterException("This action is already running", 5);
    }
    return sendToApp(call);
  }

  /** A timeout throws an exception. Temporal then calls again, and we look up the result. */
  private ToolOutcome sendToApp(PreparedCall call) {
    return save(call, toOutcome(call, appCallService.send(call)));
  }

  private ToolOutcome save(PreparedCall call, ToolOutcome outcome) {
    claimService.finish(call, outcome);
    return outcome;
  }

  private ToolOutcome askPersonToCheck(PreparedCall call, SavedToolCall earlier) {
    claimService.markForPersonCheck(call);
    return decideCallService.askToCheck(call, earlier);
  }

  private ToolOutcome toOutcome(PreparedCall call, AppResult result) {
    return result.isDone()
        ? ToolOutcome.finished(result.data(), call.tool().returnsOutsideText())
        : ToolOutcome.failed(result.problem());
  }

  private ToolOutcome preparedAnswer(PreparedCall call) {
    Object answer = call.request().rehearsal().answers().get(call.tool().name());
    return answer == null
        ? ToolOutcome.failed("This test case has no prepared answer for " + call.tool().name())
        : ToolOutcome.finished(answer, call.tool().returnsOutsideText());
  }
}
