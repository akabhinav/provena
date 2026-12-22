package com.provena.studio.release.model;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.TestCase;
import com.provena.spec.AgentBundle;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A frozen version of an agent, and how it did in its tests. */
public record AgentVersion(
    AgentBundle bundle,
    Status status,
    String note,
    UUID evaluationId,
    List<TestCase> cases,
    @Nullable EvaluationReport report,
    @Nullable Double score,
    List<String> problems,
    String createdBy,
    Instant createdAt) {

  /** The life of a version. Only one that passed its tests can be published. */
  public enum Status {
    TESTING,
    PASSED,
    FAILED,
    PUBLISHED
  }
}
