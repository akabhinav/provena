package com.provena.runtime.evaluation.model;

import com.provena.contract.knowledge.MessageQuestion.Line;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What a person and an agent said to each other in one test. A single task is a talk of one turn.
 */
public record Talk(List<Line> lines) {

  /** The first message of the person. */
  public String input() {
    return lines.getFirst().text();
  }

  /** Only what the agent said. The words of the person must not pass a check of the answer. */
  public String answers() {
    return lines.stream()
        .filter(line -> !line.isFromPerson())
        .map(Line::text)
        .collect(Collectors.joining("\n\n"));
  }

  /** What a judge reads. Both sides are shown only if they said more than one thing. */
  public String forJudge() {
    return lines.size() <= 2
        ? answers()
        : lines.stream()
            .map(line -> (line.isFromPerson() ? "Person: " : "Agent: ") + line.text())
            .collect(Collectors.joining("\n\n"));
  }
}
