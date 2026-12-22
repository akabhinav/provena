package com.provena.spec;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.InputStream;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Checks the shape of a spec against the published JSON schema. */
public final class SpecSchema {

  private static final Schema SCHEMA = load();

  private SpecSchema() {}

  /** Returns one sentence for each mistake. An empty list means that the shape is right. */
  public static List<String> problemsIn(JsonNode spec) {
    return SCHEMA.validate(spec).stream()
        .map(error -> (error.getInstanceLocation() + " " + error.getMessage()).strip())
        .toList();
  }

  private static Schema load() {
    InputStream file = SpecSchema.class.getResourceAsStream("/agent-spec.schema.json");
    return SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(file);
  }
}
