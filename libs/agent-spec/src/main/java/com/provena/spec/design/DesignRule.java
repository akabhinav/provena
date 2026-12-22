package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import java.util.List;

/** One rule about a good design. Each rule finds one kind of mistake. */
public interface DesignRule {
  List<DesignProblem> check(AgentSpec spec, DesignFacts facts);
}
