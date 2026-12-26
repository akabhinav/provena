package com.provena.studio.tenant.repository;

import com.provena.platform.security.Caller;
import com.provena.studio.tenant.model.Person;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers the names of people who signed in, so that lists can show a name and not an ID. */
@Repository
public class PersonRepository {

  private final JdbcClient jdbc;

  public PersonRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<Person> findAll() {
    return jdbc.sql("select user_id, name from person order by name").query(Person.class).list();
  }

  public void delete(UUID tenantId, UUID userId) {
    jdbc.sql("delete from person where tenant_id = :tenantId and user_id = :userId")
        .param("tenantId", tenantId)
        .param("userId", userId.toString())
        .update();
  }

  /** Writes only when the name is new, because this is called on every visit. */
  public void save(Caller caller) {
    jdbc.sql(
            """
            insert into person (tenant_id, user_id, name) values (:tenantId, :userId, :name)
            on conflict (tenant_id, user_id) do update set name = excluded.name
            where person.name <> excluded.name
            """)
        .param("tenantId", caller.tenantId())
        .param("userId", caller.userId())
        .param("name", caller.name())
        .update();
  }
}
