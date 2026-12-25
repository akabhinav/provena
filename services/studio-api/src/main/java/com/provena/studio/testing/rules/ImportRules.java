package com.provena.studio.testing.rules;

import com.provena.contract.evaluation.TestCase;
import com.provena.studio.testing.model.ImportCases.Row;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Makes test cases from the rows of a table. */
public final class ImportRules {

  private static final int LONGEST_NAME = 60;

  private ImportRules() {}

  /** A question that is a case already is left out, so the same file can be loaded again. */
  public static List<TestCase> casesFrom(List<Row> rows, Set<String> known) {
    Set<String> seen = new HashSet<>(known);
    return rows.stream()
        .filter(row -> seen.add(row.input().strip()))
        .map(ImportRules::caseFrom)
        .toList();
  }

  public static String nameFrom(String input) {
    String line = input.strip().replaceAll("\\s+", " ");
    return line.length() > LONGEST_NAME ? line.substring(0, LONGEST_NAME) + "…" : line;
  }

  private static TestCase caseFrom(Row row) {
    String rule =
        "The answer says the same as this good answer. Other words are fine, other facts are not: "
            + row.answer().strip();
    TestCase.Expectation expects =
        new TestCase.Expectation(null, null, null, null, null, null, rule);
    return new TestCase(
        UUID.randomUUID(),
        nameFrom(row.input()),
        row.input().strip(),
        Map.of(),
        false,
        expects,
        false);
  }
}
