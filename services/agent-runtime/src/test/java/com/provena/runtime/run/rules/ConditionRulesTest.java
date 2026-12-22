package com.provena.runtime.run.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.Condition;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConditionRulesTest {

  private static final Map<String, Object> KNOWN =
      Map.of(
          "input", Map.of("days", 9, "tags", List.of("VIP", "new"), "note", "", "none", List.of()));

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "{\"left\":\"{{input.days}}\",\"is\":\"less_than\",\"right\":10}|true",
        "{\"left\":\"{{input.days}}\",\"is\":\"equal\",\"right\":\"9.0\"}|true",
        "{\"left\":\"{{input.tags}}\",\"is\":\"contains\",\"right\":\"vip\"}|true",
        "{\"left\":\"{{input.tags}}\",\"is\":\"contains\",\"right\":\"vi\"}|false",
        "{\"left\":\"{{input.none}}\",\"is\":\"is_empty\"}|true",
        "{\"left\":\"{{input.missing}}\",\"is\":\"is_empty\"}|true",
        "{\"left\":\"{{input.note}}\",\"is\":\"is_not_empty\"}|false",
        "{\"all\":[{\"left\":1,\"is\":\"equal\",\"right\":1},{\"left\":1,\"is\":\"equal\",\"right\":2}]}|false",
        "{\"any\":[{\"left\":1,\"is\":\"equal\",\"right\":1},{\"left\":1,\"is\":\"equal\",\"right\":2}]}|true"
      })
  void aConditionIsTrueOnlyWhenItsWordsSaySo(String condition, boolean expected) {
    Condition read = SpecJson.MAPPER.readValue(condition, Condition.class);
    assertThat(ConditionRules.isTrue(read, KNOWN)).isEqualTo(expected);
  }
}
