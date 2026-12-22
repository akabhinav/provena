package com.provena.platform;

import io.swagger.v3.oas.models.media.Schema;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Marks fields as required in the API pages, unless the code says that they may be missing. */
@Configuration
public class ApiPagesConfig {

  @Bean
  OpenApiCustomizer requireEveryField() {
    return api -> {
      if (api.getComponents() != null && api.getComponents().getSchemas() != null) {
        api.getComponents().getSchemas().values().forEach(this::requireFields);
      }
    };
  }

  @SuppressWarnings("rawtypes")
  private void requireFields(Schema<?> schema) {
    Map<String, Schema> fields = schema.getProperties();
    if (fields != null) {
      fields.forEach((name, field) -> requireUnlessNullable(schema, name, field));
    }
  }

  private void requireUnlessNullable(Schema<?> schema, String name, Schema<?> field) {
    boolean mayBeMissing =
        Boolean.TRUE.equals(field.getNullable())
            || (field.getTypes() != null && field.getTypes().contains("null"));
    if (!mayBeMissing) {
      schema.addRequiredItem(name);
    }
  }
}
