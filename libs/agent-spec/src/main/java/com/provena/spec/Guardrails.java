package com.provena.spec;

import java.util.List;

/** Checks on what goes into and comes out of the model. */
public record Guardrails(List<String> input, List<String> output) {

  public static final String PROMPT_INJECTION = "prompt-injection";
  public static final String PERSONAL_DATA = "personal-data";
  public static final String MUST_CITE_SOURCE = "must-cite-source";
  public static final String NO_PERSONAL_DATA = "no-personal-data";

  public Guardrails {
    input = input == null ? List.of() : List.copyOf(input);
    output = output == null ? List.of() : List.copyOf(output);
  }
}
