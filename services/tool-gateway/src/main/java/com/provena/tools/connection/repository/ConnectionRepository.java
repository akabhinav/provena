package com.provena.tools.connection.repository;

import com.provena.spec.SpecJson;
import com.provena.tools.connection.model.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores connected apps. */
@Repository
public class ConnectionRepository {

  private final JdbcClient jdbc;

  public ConnectionRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, Connection connection) {
    jdbc.sql(
            """
            insert into connection (tenant_id, connection_id, name, kind, address, login, secret)
            values (:tenantId, :connectionId, :name, :kind, :address, cast(:login as jsonb), :secret)
            """)
        .param("tenantId", tenantId)
        .param("connectionId", connection.connectionId())
        .param("name", connection.name())
        .param("kind", connection.kind().name())
        .param("address", connection.address())
        .param("login", SpecJson.write(connection.login()))
        .param("secret", connection.lockedSecret(), Types.BINARY)
        .update();
  }

  public Optional<Connection> find(UUID tenantId, UUID connectionId) {
    return jdbc.sql(
            """
            select connection_id, name, kind, address, login, secret, needs_sign_in
            from connection
            where tenant_id = :tenantId and connection_id = :connectionId
            """)
        .param("tenantId", tenantId)
        .param("connectionId", connectionId)
        .query(ConnectionRepository::toConnection)
        .optional();
  }

  /** Keeps others away from this connection until the transaction ends. */
  public Optional<Connection> findAndHold(UUID tenantId, UUID connectionId) {
    return jdbc.sql(
            """
            select connection_id, name, kind, address, login, secret, needs_sign_in
            from connection
            where tenant_id = :tenantId and connection_id = :connectionId
            for update
            """)
        .param("tenantId", tenantId)
        .param("connectionId", connectionId)
        .query(ConnectionRepository::toConnection)
        .optional();
  }

  public void changeLogin(UUID tenantId, Connection connection) {
    jdbc.sql(
            """
            update connection
            set login = cast(:login as jsonb), secret = :secret, needs_sign_in = :needsSignIn
            where tenant_id = :tenantId and connection_id = :connectionId
            """)
        .param("tenantId", tenantId)
        .param("connectionId", connection.connectionId())
        .param("login", SpecJson.write(connection.login()))
        .param("secret", connection.lockedSecret(), Types.BINARY)
        .param("needsSignIn", connection.needsSignIn())
        .update();
  }

  public List<Connection> findAll(UUID tenantId) {
    return jdbc.sql(
            """
            select connection_id, name, kind, address, login, secret, needs_sign_in
            from connection
            where tenant_id = :tenantId
            order by name
            """)
        .param("tenantId", tenantId)
        .query(ConnectionRepository::toConnection)
        .list();
  }

  public boolean delete(UUID tenantId, UUID connectionId) {
    return jdbc.sql(
                "delete from connection where tenant_id = :tenantId and connection_id = :connectionId")
            .param("tenantId", tenantId)
            .param("connectionId", connectionId)
            .update()
        == 1;
  }

  private static Connection toConnection(ResultSet row, int number) throws SQLException {
    return new Connection(
        row.getObject("connection_id", UUID.class),
        row.getString("name"),
        Connection.Kind.valueOf(row.getString("kind")),
        row.getString("address"),
        SpecJson.read(row.getString("login"), Connection.Login.class),
        row.getBytes("secret"),
        row.getBoolean("needs_sign_in"));
  }
}
