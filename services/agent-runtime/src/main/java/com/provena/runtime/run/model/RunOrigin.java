package com.provena.runtime.run.model;

/** What started a run. */
public enum RunOrigin {
  CHAT,
  API,
  WEBHOOK,
  EMAIL,
  SLACK,
  A2A,
  SCHEDULE,
  TEAM,
  TEST,
  TRIAL
}
