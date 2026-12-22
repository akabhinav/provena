package com.provena.spec.design;

import com.provena.spec.SpecChange;
import java.util.List;

/** A mistake in plain words, where it is, and edits that would fix it. */
public record DesignProblem(String rule, String message, String path, List<SpecChange> fix) {

  public static DesignProblem withoutFix(String rule, String message, String path) {
    return new DesignProblem(rule, message, path, List.of());
  }
}
