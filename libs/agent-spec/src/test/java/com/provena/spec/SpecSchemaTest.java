package com.provena.spec;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class SpecSchemaTest {

  static final String GOOD =
      """
      {"id":"invoice-checker","name":"Invoice checker","type":"task","role":"Checks invoices",
       "model":{"tier":"balanced"},
       "limits":{"steps":12,"minutes":10,"tokens":40000,"cost":{"amount":20,"currency":"INR"}}}
      """;

  @Test
  void aCompleteSpecHasNoProblems() {
    assertThat(SpecSchema.problemsIn(SpecJson.MAPPER.readTree(GOOD))).isEmpty();
  }

  @ParameterizedTest(name = "{0} = {1}")
  @CsvSource(
      delimiter = '|',
      value = {
        "/id|\"Has Spaces\"",
        "/name|\"\"",
        "/type|\"wizard\"",
        "/role|\"\"",
        "/model/tier|\"huge\"",
        "/limits/steps|0",
        "/limits/minutes|100000",
        "/limits/cost/currency|\"rupees\"",
        "/tools|[{\"name\":\"refund\",\"autonomy\":\"act\"}]",
        "/surprise|true"
      })
  void eachBrokenFieldIsRejectedByName(String path, String brokenValue) {
    Object value = SpecJson.MAPPER.readValue(brokenValue, Object.class);
    JsonNode broken =
        SpecEditor.apply(
            SpecJson.MAPPER.readTree(GOOD),
            List.of(new SpecChange(SpecChange.Kind.SET, path, value)));

    String field = path.substring(path.lastIndexOf('/') + 1);
    assertThat(SpecSchema.problemsIn(broken)).anyMatch(problem -> problem.contains(field));
  }
}
