package com.provena.studio.testing.model;

import com.provena.contract.evaluation.TestCase;
import java.util.UUID;

/** A test case in the studio. Only a confirmed one counts at the release gate. */
public record SavedTestCase(UUID agentId, TestCase content, Origin origin, boolean isConfirmed) {

  /** Where a test case came from. */
  public enum Origin {
    PERSON,
    COPILOT,
    RUN,
    DOCUMENT,
    TABLE,
    TEMPLATE
  }

  public static SavedTestCase confirmed(UUID agentId, TestCase test, Origin origin) {
    return new SavedTestCase(agentId, withId(test, UUID.randomUUID()), origin, true);
  }

  public static TestCase withId(TestCase test, UUID caseId) {
    return new TestCase(
        caseId,
        test.name(),
        test.input(),
        test.toolAnswers(),
        test.isApproved(),
        test.expects(),
        test.isCritical(),
        test.person());
  }
}
