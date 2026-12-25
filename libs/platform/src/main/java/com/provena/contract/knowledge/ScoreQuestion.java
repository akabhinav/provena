package com.provena.contract.knowledge;

import java.util.List;

/** Asks the AI judge how well a run did. One question for all metrics costs one model call. */
public record ScoreQuestion(List<Asked> metrics, String input, String work, String answer) {

  /** One metric and what it measures. */
  public record Asked(String name, String rule) {}
}
