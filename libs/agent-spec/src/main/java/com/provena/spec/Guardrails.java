package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Checks on what goes into and comes out of the model. "Always" and "never" are short rules that
 * win over the instructions of the agent.
 */
public record Guardrails(
    List<String> input,
    List<String> output,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> always,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> never) {

  public static final String PROMPT_INJECTION = "prompt-injection";
  public static final String PERSONAL_DATA = "personal-data";
  public static final String MUST_CITE_SOURCE = "must-cite-source";
  public static final String NO_PERSONAL_DATA = "no-personal-data";

  /** A second model reads each answer before anybody else does. */
  public static final String ANSWER_CHECK = "answer-check";

  public Guardrails {
    input = input == null ? List.of() : List.copyOf(input);
    output = output == null ? List.of() : List.copyOf(output);
    always = always == null ? List.of() : List.copyOf(always);
    never = never == null ? List.of() : List.copyOf(never);
  }

  public static Guardrails of(List<String> input, List<String> output) {
    return new Guardrails(input, output, List.of(), List.of());
  }

  public boolean checksAnswers() {
    return output.contains(ANSWER_CHECK);
  }
}
