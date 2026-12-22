package com.provena.runtime.temporal;

import com.provena.runtime.evaluation.workflow.EvaluationActivitiesImpl;
import com.provena.runtime.evaluation.workflow.EvaluationWorkflowImpl;
import com.provena.runtime.run.workflow.AgentRunWorkflowImpl;
import com.provena.runtime.run.workflow.Queues;
import com.provena.runtime.run.workflow.RunActivitiesImpl;
import com.provena.runtime.run.workflow.StepActivitiesImpl;
import com.provena.runtime.watch.workflow.WatchActivitiesImpl;
import com.provena.runtime.watch.workflow.WatchWorkflowImpl;
import io.temporal.client.WorkflowClient;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import io.temporal.worker.WorkerFactoryOptions;
import io.temporal.worker.WorkerOptions;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/** Starts a worker for each queue of this process, and lets running steps finish on shutdown. */
@Component
public class Workers implements SmartLifecycle {

  private static final Duration TIME_TO_FINISH = Duration.ofSeconds(25);

  private final WorkerFactory factory;

  public Workers(
      WorkflowClient client,
      TemporalSettings settings,
      RunActivitiesImpl runActivities,
      StepActivitiesImpl stepActivities,
      WatchActivitiesImpl watchActivities,
      EvaluationActivitiesImpl evaluationActivities) {
    this.factory =
        WorkerFactory.newInstance(
            client,
            WorkerFactoryOptions.newBuilder().setWorkerInterceptors(new SignsOfLife()).build());
    for (String queue : settings.queues()) {
      Worker worker = factory.newWorker(queue, optionsFor(queue));
      switch (queue) {
        case Queues.RUNS -> {
          worker.registerWorkflowImplementationTypes(
              AgentRunWorkflowImpl.class, WatchWorkflowImpl.class);
          worker.registerActivitiesImplementations(runActivities, watchActivities);
        }
        case Queues.TESTS -> {
          worker.registerWorkflowImplementationTypes(EvaluationWorkflowImpl.class);
          worker.registerActivitiesImplementations(evaluationActivities);
        }
        case Queues.MODELS, Queues.READS, Queues.WRITES, Queues.SEARCH ->
            worker.registerActivitiesImplementations(stepActivities);
        default -> throw new IllegalArgumentException("There is no queue called " + queue);
      }
    }
  }

  /** Steps mostly wait for the network, so virtual threads let one worker hold many of them. */
  private WorkerOptions optionsFor(String queue) {
    int activitiesAtOnce = Queues.WRITES.equals(queue) ? 50 : 200;
    return WorkerOptions.newBuilder()
        .setMaxConcurrentActivityExecutionSize(activitiesAtOnce)
        .setUsingVirtualThreadsOnActivityWorker(true)
        .build();
  }

  @Override
  public void start() {
    factory.start();
  }

  @Override
  public void stop() {
    factory.shutdown();
    factory.awaitTermination(TIME_TO_FINISH.toSeconds(), TimeUnit.SECONDS);
  }

  @Override
  public boolean isRunning() {
    return factory.isStarted() && !factory.isShutdown();
  }
}
