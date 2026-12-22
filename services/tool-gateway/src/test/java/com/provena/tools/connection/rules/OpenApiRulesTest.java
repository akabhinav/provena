package com.provena.tools.connection.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.SpecJson;
import com.provena.spec.ToolRisk;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OpenApiRulesTest {

  private static final String API =
      """
      {"paths":{"/refunds/{order_id}":{"post":{"operationId":"createRefund","summary":"Creates a refund",
        "parameters":[{"name":"order_id","in":"path","required":true,"schema":{"type":"string"}},
                      {"name":"Idempotency-Key","in":"header","schema":{"type":"string"}},
                      {"name":"notify","in":"query","schema":{"type":"boolean"}}],
        "requestBody":{"content":{"application/json":{"schema":{"$ref":"#/components/schemas/Refund"}}}}}}},
       "components":{"schemas":{"Refund":{"type":"object","required":["amount"],
         "properties":{"amount":{"type":"number"},"self":{"$ref":"#/components/schemas/Refund"}}}}}}
      """;

  @Test
  void anOperationBecomesOneToolWithAllItsFields() {
    Connection shop =
        new Connection(
            UUID.randomUUID(), "shop", Connection.Kind.REST, "https://shop.example", null, null);

    Tool tool = OpenApiRules.toolsIn(SpecJson.MAPPER.readTree(API), shop).getFirst();

    assertThat(tool.name()).isEqualTo("shop.create_refund");
    assertThat(tool.risk()).isEqualTo(ToolRisk.WRITE);
    assertThat(tool.route().repeatKeyHeader()).isEqualTo("Idempotency-Key");
    assertThat(tool.route().queryFields()).containsExactly("notify");
    assertThat(tool.inputSchema().get("required")).isEqualTo(List.of("order_id", "amount"));
  }
}
