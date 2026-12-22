package com.provena.studio.testing.repository;

import com.provena.contract.evaluation.TestCase;
import com.provena.spec.SpecJson;
import com.provena.studio.testing.model.SavedTestCase;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores test cases. */
@Repository
public class TestCaseRepository {

  private final JdbcClient jdbc;

  public TestCaseRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, SavedTestCase testCase) {
    jdbc.sql(
            """
            insert into test_case (tenant_id, case_id, agent_id, content, origin, confirmed)
            values (:tenantId, :caseId, :agentId, cast(:content as jsonb), :origin, :confirmed)
            on conflict (tenant_id, case_id) do update
            set content = excluded.content, confirmed = excluded.confirmed
            where test_case.agent_id = excluded.agent_id
            """)
        .param("tenantId", tenantId)
        .param("caseId", testCase.content().caseId())
        .param("agentId", testCase.agentId())
        .param("content", SpecJson.write(testCase.content()))
        .param("origin", testCase.origin().name())
        .param("confirmed", testCase.isConfirmed())
        .update();
  }

  public List<SavedTestCase> findAll(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            """
            select agent_id, content, origin, confirmed
            from test_case
            where tenant_id = :tenantId and agent_id = :agentId
            order by created_at
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query((row, number) ->
            new SavedTestCase(
                row.getObject("agent_id", UUID.class),
                SpecJson.read(row.getString("content"), TestCase.class),
                SavedTestCase.Origin.valueOf(row.getString("origin")),
                row.getBoolean("confirmed")))
        .list();
  }

  public void delete(UUID tenantId, UUID agentId, UUID caseId) {
    jdbc.sql(
            """
            delete from test_case
            where tenant_id = :tenantId and agent_id = :agentId and case_id = :caseId
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("caseId", caseId)
        .update();
  }
}
