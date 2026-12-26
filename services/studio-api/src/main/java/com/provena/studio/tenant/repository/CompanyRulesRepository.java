package com.provena.studio.tenant.repository;

import com.provena.platform.security.Caller;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores the rules that every agent of a company must follow. */
@Repository
public class CompanyRulesRepository {

  private final JdbcClient jdbc;

  public CompanyRulesRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<String> find(UUID tenantId) {
    return jdbc.sql("select text from company_rules where tenant_id = :tenantId and text <> ''")
        .param("tenantId", tenantId)
        .query(String.class)
        .optional();
  }

  public void save(Caller caller, String text) {
    jdbc.sql(
            """
            insert into company_rules (tenant_id, text, changed_by)
            values (:tenantId, :text, :userId)
            on conflict (tenant_id) do update
            set text = excluded.text, changed_by = excluded.changed_by, changed_at = now()
            """)
        .param("tenantId", caller.tenantId())
        .param("text", text)
        .param("userId", caller.userId())
        .update();
  }

  /** Agents at work whose version was made before the rules changed. */
  public List<String> findBehind(UUID tenantId) {
    return jdbc.sql(
            """
            select version.bundle -> 'spec' ->> 'name'
            from live_agent live
            join agent_version version using (tenant_id, agent_id)
            left join company_rules rules using (tenant_id)
            where live.tenant_id = :tenantId and version.version = live.live_version
              and version.bundle ->> 'companyRules' is distinct from nullif(rules.text, '')
            order by 1
            """)
        .param("tenantId", tenantId)
        .query(String.class)
        .list();
  }
}
