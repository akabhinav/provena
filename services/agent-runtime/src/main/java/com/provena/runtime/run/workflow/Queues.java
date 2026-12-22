package com.provena.runtime.run.workflow;

/** The names of the task queues. Each kind of work can be scaled on its own. */
public final class Queues {
  public static final String RUNS = "runs";
  public static final String MODELS = "models";
  public static final String READS = "reads";
  public static final String WRITES = "writes";
  public static final String SEARCH = "search";
  public static final String TESTS = "tests";

  private Queues() {}
}
