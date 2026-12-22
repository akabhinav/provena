package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Compares a value the agent chose with the business app's own record. */
public record RecordCheck(String field, Rule rule, String record) {

  /** How the two values must relate. */
  public enum Rule {
    @JsonProperty("equals")
    EQUALS,
    @JsonProperty("at_most")
    AT_MOST
  }

  /** The read tool that fetches the trusted record, such as orders.get. */
  public String recordTool() {
    return record.split("#", 2)[0];
  }

  /** The field to read from that record, such as amount_paid. */
  public String recordField() {
    return record.contains("#") ? record.split("#", 2)[1] : field;
  }
}
