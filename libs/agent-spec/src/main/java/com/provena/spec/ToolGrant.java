package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** One tool the agent may use, and the limits on that use. */
public record ToolGrant(
    String name,
    Autonomy autonomy,
    @Nullable String approver,
    @JsonProperty("acts_alone_up_to") @Nullable SpendLimit actsAloneUpTo,
    List<RecordCheck> verify) {

  public ToolGrant {
    verify = verify == null ? List.of() : List.copyOf(verify);
  }

  /** The role that may approve this action, without the "role:" prefix. */
  public String approverRole() {
    return approver == null ? "manager" : approver.substring("role:".length());
  }
}
