package com.provena.runtime.run.workflow;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.model.RunPlan;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Runs can wait for days, so a new release meets runs that an older one started. Each file in
 * old-runs is such a run. If this test fails, do not replace the file. Guard the change in the
 * workflow with Workflow.getVersion, and add a new file for the new way.
 */
class OldRunsStillWorkTest {

  private static final Path FOLDER = Path.of("src/test/resources/old-runs");

  private final ScriptedSteps steps = new ScriptedSteps();
  private final TemporalForTests temporal = new TemporalForTests(steps);

  @AfterEach
  void tearDown() {
    temporal.close();
  }

  @ParameterizedTest
  @MethodSource("oldRuns")
  void aRunOfAnOlderReleaseGoesOnWithTodaysCode(Path oldRun) {
    assertThatCode(() -> temporal.replay(Files.readString(oldRun))).doesNotThrowAnyException();
  }

  /** Makes a new file: mvn test -pl services/agent-runtime -Dtest=OldRuns* -DnewOldRun=name */
  @Test
  @EnabledIfSystemProperty(named = "newOldRun", matches = "[a-z0-9.-]+")
  void saveARunForTheFuture() throws IOException {
    steps.modelSays(tool("invoices.get"));
    steps.modelSays(tool("payments.schedule"));
    steps.modelSays();
    steps.nextOutcomes.addAll(
        List.of(ToolOutcome.Status.FINISHED, ToolOutcome.Status.NEEDS_APPROVAL));
    steps.whenAsked =
        approvalId -> new PersonDecision(approvalId, ApprovalVerdict.APPROVED, null, null);
    RunPlan plan = steps.plan();
    temporal.start(plan).run(plan);
    Files.createDirectories(FOLDER);
    Files.writeString(
        FOLDER.resolve(System.getProperty("newOldRun") + ".json"),
        temporal.historyOf(plan.runId()));
  }

  private static ToolRequest tool(String name) {
    return new ToolRequest("request", name, Map.of("amount", 10));
  }

  static List<Path> oldRuns() throws IOException {
    try (Stream<Path> files = Files.list(FOLDER)) {
      return files.sorted().toList();
    }
  }
}
