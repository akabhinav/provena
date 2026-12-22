package com.provena.contract.approval;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What a person decided about an action. */
public enum ApprovalVerdict {
  @JsonProperty("approved")
  APPROVED,
  @JsonProperty("rejected")
  REJECTED,
  @JsonProperty("edited")
  EDITED,
  @JsonProperty("happened")
  HAPPENED,
  @JsonProperty("never_happened")
  NEVER_HAPPENED,
  @JsonProperty("expired")
  EXPIRED
}
