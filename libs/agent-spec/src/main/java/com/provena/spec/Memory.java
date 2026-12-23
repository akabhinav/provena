package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What an agent keeps from one run to the next.
 *
 * @param about what is worth keeping, in the words of the builder
 * @param shared true if other agents that share their memory may read its facts and lessons
 * @param keepDays after how many days it forgets. Without it, only a person or the agent deletes
 */
public record Memory(
    List<Kind> kinds,
    @Nullable String about,
    boolean shared,
    @JsonProperty("keep_days") @Nullable Integer keepDays) {

  public Memory {
    kinds = kinds == null ? List.of() : List.copyOf(kinds);
  }

  public boolean has(Kind kind) {
    return kinds.contains(kind);
  }

  /** The kinds that an agent saves itself. The platform saves the cases. */
  public List<Kind> savedByAgent() {
    return kinds.stream().filter(kind -> kind != Kind.CASES).toList();
  }

  /** What a memory is about. */
  public enum Kind {
    @JsonProperty("facts")
    FACTS,
    @JsonProperty("lessons")
    LESSONS,
    @JsonProperty("people")
    PEOPLE,
    @JsonProperty("cases")
    CASES
  }
}
