package com.provena.runtime.run.model;

/** Where a run stands. */
public enum RunStatus {
  QUEUED,
  RUNNING,
  WAITING,
  FINISHED,
  FAILED,
  STOPPED;

  public boolean isOver() {
    return this == FINISHED || this == FAILED || this == STOPPED;
  }
}
