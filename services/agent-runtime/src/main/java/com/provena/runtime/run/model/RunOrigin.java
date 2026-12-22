package com.provena.runtime.run.model;

/** What started a run. */
public enum RunOrigin {
  CHAT,
  API,
  WEBHOOK,
  EMAIL,
  SLACK,
  SCHEDULE,
  TEAM,
  TEST
}
