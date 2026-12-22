package com.provena.runtime.evaluation.repository;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationReport.CaseResult;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores evaluations and the result of each case. */
@Repository
public class EvaluationRepository {

  private final JdbcClient jdbc;

  public EvaluationRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, EvaluationRequest request) {
    jdbc.sql(
            """
            insert into evaluation (tenant_id, evaluation_id, request)
            values (:tenantId, :evaluationId, cast(:request as jsonb))
            on conflict do nothing
            """)
        .param("tenantId", tenantId)
        .param("evaluationId", request.evaluationId())
        .param("request", SpecJson.write(request))
        .update();
  }

  public Optional<EvaluationRequest> findRequest(UUID tenantId, UUID evaluationId) {
    return jdbc.sql(
            "select request from evaluation where tenant_id = :tenantId and evaluation_id = :evaluationId")
        .param("tenantId", tenantId)
        .param("evaluationId", evaluationId)
        .query((row, number) -> SpecJson.read(row.getString("request"), EvaluationRequest.class))
        .optional();
  }

  public void saveResult(UUID tenantId, UUID evaluationId, CaseResult result) {
    jdbc.sql(
            """
            insert into evaluation_result (tenant_id, evaluation_id, case_id, result)
            values (:tenantId, :evaluationId, :caseId, cast(:result as jsonb))
            on conflict (tenant_id, evaluation_id, case_id) do update set result = excluded.result
            """)
        .param("tenantId", tenantId)
        .param("evaluationId", evaluationId)
        .param("caseId", result.caseId())
        .param("result", SpecJson.write(result))
        .update();
  }

  public void markFinished(UUID tenantId, UUID evaluationId) {
    jdbc.sql(
            """
            update evaluation set finished = true
            where tenant_id = :tenantId and evaluation_id = :evaluationId
            """)
        .param("tenantId", tenantId)
        .param("evaluationId", evaluationId)
        .update();
  }

  public Optional<EvaluationReport> findReport(UUID tenantId, UUID evaluationId) {
    List<CaseResult> results =
        jdbc.sql(
                """
                select result from evaluation_result
                where tenant_id = :tenantId and evaluation_id = :evaluationId
                """)
            .param("tenantId", tenantId)
            .param("evaluationId", evaluationId)
            .query((row, number) -> SpecJson.read(row.getString("result"), CaseResult.class))
            .list();
    return jdbc.sql(
            "select finished from evaluation where tenant_id = :tenantId and evaluation_id = :evaluationId")
        .param("tenantId", tenantId)
        .param("evaluationId", evaluationId)
        .query(Boolean.class)
        .optional()
        .map(finished -> new EvaluationReport(evaluationId, finished, results));
  }
}
