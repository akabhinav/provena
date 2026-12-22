package com.provena.runtime.temporal;

import io.temporal.activity.ActivityExecutionContext;
import io.temporal.client.ActivityCompletionException;
import io.temporal.common.interceptors.ActivityInboundCallsInterceptor;
import io.temporal.common.interceptors.ActivityInboundCallsInterceptorBase;
import io.temporal.common.interceptors.WorkerInterceptorBase;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Tells Temporal every few seconds that a step is still being worked on. When a server dies, the
 * signs stop, and another server takes over the step at once.
 */
class SignsOfLife extends WorkerInterceptorBase {

  private static final int EVERY_SECONDS = 5;

  private final ScheduledExecutorService clock =
      Executors.newSingleThreadScheduledExecutor(
          Thread.ofPlatform().daemon().name("signs-of-life").factory());

  @Override
  public ActivityInboundCallsInterceptor interceptActivity(ActivityInboundCallsInterceptor next) {
    return new StepWithSigns(next, clock);
  }

  private static final class StepWithSigns extends ActivityInboundCallsInterceptorBase {

    private final ScheduledExecutorService clock;
    private ActivityExecutionContext context;

    StepWithSigns(ActivityInboundCallsInterceptor next, ScheduledExecutorService clock) {
      super(next);
      this.clock = clock;
    }

    @Override
    public void init(ActivityExecutionContext newContext) {
      this.context = newContext;
      super.init(newContext);
    }

    @Override
    public ActivityOutput execute(ActivityInput input) {
      ScheduledFuture<?> signs =
          clock.scheduleAtFixedRate(this::giveSign, EVERY_SECONDS, EVERY_SECONDS, TimeUnit.SECONDS);
      try {
        return super.execute(input);
      } finally {
        signs.cancel(false);
      }
    }

    private void giveSign() {
      try {
        context.heartbeat(null);
      } catch (ActivityCompletionException noLongerWanted) {
        // The run was stopped or timed out. The step ends by itself, and its result is ignored.
      }
    }
  }
}
