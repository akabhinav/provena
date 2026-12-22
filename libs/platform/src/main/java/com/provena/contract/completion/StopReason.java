package com.provena.contract.completion;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Why the model stopped writing. */
public enum StopReason {
  @JsonProperty("finished")
  FINISHED,
  @JsonProperty("too_long")
  TOO_LONG,
  @JsonProperty("declined")
  DECLINED
}
