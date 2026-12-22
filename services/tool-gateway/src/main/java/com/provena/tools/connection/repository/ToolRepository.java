package com.provena.tools.connection.repository;

import com.provena.spec.SpecJson;
import com.provena.spec.ToolRisk;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.model.ToolChange;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores the tools of connected apps. */
@Repository
public class ToolRepository {

  private static final String COLUMNS =
      "name, connection_id, description, input_schema, risk, outside_text, required_role, route";

  private final JdbcClient jdbc;

  public ToolRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Importing again updates the shape of a tool, but keeps the risk that an admin chose. */
  public void save(UUID tenantId, Tool tool) {
    jdbc.sql(
            """
            insert into tool
              (tenant_id, name, connection_id, description, input_schema, risk, outside_text, route)
            values (:tenantId, :name, :connectionId, :description, cast(:schema as jsonb),
                    :risk, :outsideText, cast(:route as jsonb))
            on conflict (tenant_id, name) do update
            set description = excluded.description,
                input_schema = excluded.input_schema,
                route = excluded.route
            where tool.connection_id = excluded.connection_id
            """)
        .param("tenantId", tenantId)
        .param("name", tool.name())
        .param("connectionId", tool.connectionId())
        .param("description", tool.description())
        .param("schema", SpecJson.write(tool.inputSchema()))
        .param("risk", tool.risk().name())
        .param("outsideText", tool.returnsOutsideText())
        .param("route", SpecJson.write(tool.route()))
        .update();
  }

  public Optional<Tool> find(UUID tenantId, String name) {
    return jdbc.sql("select " + COLUMNS + " from tool where tenant_id = :tenantId and name = :name")
        .param("tenantId", tenantId)
        .param("name", name)
        .query(ToolRepository::toTool)
        .optional();
  }

  public List<Tool> findAll(UUID tenantId) {
    return jdbc.sql("select " + COLUMNS + " from tool where tenant_id = :tenantId order by name")
        .param("tenantId", tenantId)
        .query(ToolRepository::toTool)
        .list();
  }

  public boolean change(UUID tenantId, String name, ToolChange change) {
    return jdbc.sql(
                """
                update tool
                set risk = :risk, outside_text = :outsideText, required_role = :role,
                    description = coalesce(:description, description)
                where tenant_id = :tenantId and name = :name
                """)
            .param("risk", change.risk().name())
            .param("outsideText", change.returnsOutsideText())
            .param("role", change.requiredRole())
            .param("description", change.description())
            .param("tenantId", tenantId)
            .param("name", name)
            .update()
        == 1;
  }

  private static Tool toTool(ResultSet row, int number) throws SQLException {
    return new Tool(
        row.getString("name"),
        row.getObject("connection_id", UUID.class),
        row.getString("description"),
        SpecJson.readValues(row.getString("input_schema")),
        ToolRisk.valueOf(row.getString("risk")),
        row.getBoolean("outside_text"),
        row.getString("required_role"),
        SpecJson.read(row.getString("route"), Tool.Route.class));
  }
}
