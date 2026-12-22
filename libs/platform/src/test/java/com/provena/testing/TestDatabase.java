package com.provena.testing;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** A real Postgres in a container, with the same two users as production. */
public final class TestDatabase {

  private static final PostgreSQLContainer POSTGRES = start();

  private TestDatabase() {}

  /** Creates a fresh schema and runs the migrations in it. */
  public static DataSource create(String schema, String... locations) {
    String[] all =
        Stream.concat(Stream.of("classpath:db/common"), Stream.of(locations))
            .toArray(String[]::new);
    Flyway.configure()
        .dataSource(url(schema), "provena_owner", "provena_owner")
        .schemas(schema)
        .locations(all)
        .load()
        .migrate();
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(url(schema));
    config.setUsername("provena_app");
    config.setPassword("provena_app");
    config.setMaximumPoolSize(24);
    return new HikariDataSource(config);
  }

  private static String url(String schema) {
    return POSTGRES.getJdbcUrl() + "&currentSchema=" + schema;
  }

  private static PostgreSQLContainer start() {
    DockerImageName image =
        DockerImageName.parse("pgvector/pgvector:1.0.0-pg18-trixie")
            .asCompatibleSubstituteFor("postgres");
    PostgreSQLContainer container =
        new PostgreSQLContainer(image).withDatabaseName("provena").withInitScript("test-users.sql");
    container.start();
    return container;
  }
}
