package com.provena.contract.knowledge;

import java.util.List;

/** Asks what a played person says next to an agent. */
public record MessageQuestion(String who, String goal, List<Line> talk) {

  /** Something that was said in the talk so far. */
  public record Line(boolean isFromPerson, String text) {}
}
