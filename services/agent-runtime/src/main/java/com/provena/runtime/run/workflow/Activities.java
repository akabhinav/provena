package com.provena.runtime.run.workflow;

import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.workflow.Workflow;
import java.time.Duration;

/** Creates the activity stubs, with the time limits and retries of each kind of work. */
final class Activities {

  private static final Duration LONGEST_SANDBOX = Duration.ofMinutes(16);

  private static final Duration SIGN_OF_LIFE = Duration.ofSeconds(15);

  private Activities() {}

  static RunActivities records() {
    return Workflow.newActivityStub(
        RunActivities.class,
        options(Queues.RUNS, Duration.ofSeconds(30), 10, Duration.ofSeconds(1)));
  }

  /** A failed reply must not hold the run, so it is tried only a few times. */
  static RunActivities replies() {
    return Workflow.newActivityStub(
        RunActivities.class,
        options(Queues.RUNS, Duration.ofSeconds(30), 4, Duration.ofSeconds(5)));
  }

  /** The judge is a model, so it gets more time. Without its view, a person can still compare. */
  static RunActivities judge() {
    return Workflow.newActivityStub(
        RunActivities.class,
        options(Queues.RUNS, Duration.ofSeconds(90), 4, Duration.ofSeconds(5)));
  }

  static ModelActivities models() {
    return Workflow.newActivityStub(
        ModelActivities.class,
        options(Queues.MODELS, Duration.ofMinutes(2), 5, Duration.ofSeconds(2)));
  }

  static ReadActivities reads() {
    return Workflow.newActivityStub(
        ReadActivities.class,
        options(Queues.READS, Duration.ofSeconds(30), 5, Duration.ofSeconds(1)));
  }

  static ReadActivities slowReads() {
    return Workflow.newActivityStub(
        ReadActivities.class, options(Queues.READS, LONGEST_SANDBOX, 2, Duration.ofSeconds(5)));
  }

  /** The tool gateway makes a repeated write safe, so trying again never does it twice. */
  static WriteActivities writes() {
    return Workflow.newActivityStub(
        WriteActivities.class,
        options(Queues.WRITES, Duration.ofSeconds(60), 6, Duration.ofSeconds(5)));
  }

  static WriteActivities slowWrites() {
    return Workflow.newActivityStub(
        WriteActivities.class, options(Queues.WRITES, LONGEST_SANDBOX, 2, Duration.ofSeconds(5)));
  }

  static SearchActivities search() {
    return Workflow.newActivityStub(
        SearchActivities.class,
        options(Queues.SEARCH, Duration.ofSeconds(10), 3, Duration.ofSeconds(1)));
  }

  static ActivityOptions options(String queue, Duration limit, int tries, Duration firstPause) {
    return ActivityOptions.newBuilder()
        .setTaskQueue(queue)
        .setStartToCloseTimeout(limit)
        // If a server dies, its steps start again elsewhere after this time, not after the limit.
        .setHeartbeatTimeout(SIGN_OF_LIFE)
        .setRetryOptions(
            RetryOptions.newBuilder()
                .setMaximumAttempts(tries)
                .setInitialInterval(firstPause)
                .setMaximumInterval(Duration.ofMinutes(1))
                .build())
        .build();
  }
}
