package com.provena.runtime.run.model;

/** What started a run. */
public enum RunOrigin {
  CHAT,
  API,
  WEBHOOK,
  EMAIL,
  SLACK,
  A2A,
  WEBSITE,
  WHATSAPP,
  SCHEDULE,
  TEAM,
  TEST,
  /** A builder talks with a draft. */
  DRAFT,
  TRIAL
}
