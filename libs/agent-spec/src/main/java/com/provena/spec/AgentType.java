package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The kinds of agent a person can build. */
public enum AgentType {
  @JsonProperty("task")
  TASK,
  @JsonProperty("assistant")
  ASSISTANT,
  @JsonProperty("workflow")
  WORKFLOW,
  @JsonProperty("watcher")
  WATCHER,
  @JsonProperty("team")
  TEAM,
  @JsonProperty("code")
  CODE,
  @JsonProperty("browser")
  BROWSER,
  @JsonProperty("custom")
  CUSTOM
}
