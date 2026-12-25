package com.provena.studio.testing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.evaluation.TestCase;
import com.provena.studio.testing.model.ImportCases.Row;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ImportRulesTest {

  @Test
  void aQuestionThatIsKnownOrComesTwiceIsLeftOut() {
    List<Row> rows =
        List.of(
            new Row("How much leave?", "24"),
            new Row("Known", "x"),
            new Row("How much leave? ", "25"));
    List<TestCase> cases = ImportRules.casesFrom(rows, Set.of("Known"));
    assertThat(cases).hasSize(1);
    assertThat(cases.getFirst().expects().judgeBy()).endsWith("not: 24");
  }

  @Test
  void aLongQuestionGetsAShortName() {
    assertThat(ImportRules.nameFrom("a\n b")).isEqualTo("a b");
    assertThat(ImportRules.nameFrom("a".repeat(100))).hasSize(61).endsWith("…");
  }
}
