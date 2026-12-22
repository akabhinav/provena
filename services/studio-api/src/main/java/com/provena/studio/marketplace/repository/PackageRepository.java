package com.provena.studio.marketplace.repository;

import com.provena.platform.signing.SignedText;
import com.provena.spec.SpecJson;
import com.provena.studio.marketplace.model.AgentPackage;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Stores shared packages. Every company can read them, so the service checks who may change one.
 */
@Repository
public class PackageRepository {

  private final JdbcClient jdbc;

  public PackageRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(AgentPackage shared) {
    jdbc.sql(
            """
            insert into package
              (package_id, publisher_tenant, publisher_name, short_name, version, summary, signed)
            values
              (:packageId, :tenant, :publisherName, :shortName, :version, :summary, cast(:signed as jsonb))
            """)
        .param("packageId", shared.packageId())
        .param("tenant", shared.publisherTenant())
        .param("publisherName", shared.publisherName())
        .param("shortName", shared.shortName())
        .param("version", shared.version())
        .param("summary", shared.summary())
        .param("signed", SpecJson.write(shared.signed()))
        .update();
  }

  public List<AgentPackage> findAll() {
    return jdbc.sql("select * from package order by installs desc, created_at desc limit 500")
        .query(PackageRepository::toPackage)
        .list();
  }

  public Optional<AgentPackage> find(UUID packageId) {
    return jdbc.sql("select * from package where package_id = :packageId")
        .param("packageId", packageId)
        .query(PackageRepository::toPackage)
        .optional();
  }

  public void countInstall(UUID packageId) {
    jdbc.sql("update package set installs = installs + 1 where package_id = :packageId")
        .param("packageId", packageId)
        .update();
  }

  public void setStatus(UUID packageId, AgentPackage.Status status) {
    jdbc.sql("update package set status = :status where package_id = :packageId")
        .param("status", status.name())
        .param("packageId", packageId)
        .update();
  }

  private static AgentPackage toPackage(ResultSet row, int number) throws SQLException {
    return new AgentPackage(
        row.getObject("package_id", UUID.class),
        row.getObject("publisher_tenant", UUID.class),
        row.getString("publisher_name"),
        row.getString("short_name"),
        row.getInt("version"),
        row.getString("summary"),
        SpecJson.read(row.getString("signed"), SignedText.class),
        AgentPackage.Status.valueOf(row.getString("status")),
        row.getInt("installs"),
        row.getTimestamp("created_at").toInstant());
  }
}
