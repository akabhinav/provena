package com.provena.runtime.run.workflow;

import com.provena.platform.error.PlatformException;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.error.TryAgainLaterException;
import io.temporal.failure.ApplicationFailure;
import java.time.Duration;
import java.util.function.Supplier;

/** Tells Temporal which errors are worth another try, and when. */
public final class ActivityFailures {

  private ActivityFailures() {}

  public static <T> T translate(Supplier<T> work) {
    try {
      return work.get();
    } catch (RemoteCallException failure) {
      throw failure.isTemporary() ? later(failure, failure.afterSeconds()) : never(failure);
    } catch (TryAgainLaterException failure) {
      throw later(failure, failure.afterSeconds());
    } catch (PlatformException failure) {
      throw never(failure);
    }
  }

  private static ApplicationFailure later(PlatformException failure, int afterSeconds) {
    if (afterSeconds <= 0) {
      return ApplicationFailure.newFailure(failure.getMessage(), failure.code());
    }
    return ApplicationFailure.newFailureWithCauseAndDelay(
        failure.getMessage(), failure.code(), null, Duration.ofSeconds(afterSeconds));
  }

  private static ApplicationFailure never(PlatformException failure) {
    return ApplicationFailure.newNonRetryableFailure(failure.getMessage(), failure.code());
  }
}
