package com.provena.spec.design;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.AgentSpec;
import com.provena.spec.SpecEditor;
import com.provena.spec.SpecJson;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolRisk;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class DesignRulesTest {

  private static final DesignFacts FACTS =
      new DesignFacts(
          Map.of(
              "orders.get", tool("orders.get", ToolRisk.READ),
              "refunds.create", tool("refunds.create", ToolRisk.MONEY)),
          Set.of("refund-policy"),
          Map.of("helper", helperThatCallsUsBack()));

  @Test
  void aCarefulDesignHasNoProblems() {
    assertThat(problems("{}")).isEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "tool-not-connected|{\"tools\":[{\"name\":\"crm.get\",\"autonomy\":\"act\"}]}",
        "missing-approver|{\"tools\":[{\"name\":\"refunds.create\",\"autonomy\":\"ask_first\"}]}",
        "builder-approves|{\"tools\":[{\"name\":\"refunds.create\",\"autonomy\":\"ask_first\",\"approver\":\"role:builder\"}]}",
        "unlimited-spending|{\"tools\":[{\"name\":\"refunds.create\",\"autonomy\":\"act\",\"approver\":\"role:manager\"}]}",
        "unchecked-amount|{\"tools\":[{\"name\":\"refunds.create\",\"autonomy\":\"act\",\"approver\":\"role:manager\",\"acts_alone_up_to\":{\"field\":\"amount\",\"max\":1,\"per_day\":2,\"currency\":\"INR\"}}]}",
        "record-not-readable|{\"tools\":[{\"name\":\"refunds.create\",\"autonomy\":\"ask_first\",\"approver\":\"role:manager\",\"verify\":[{\"field\":\"amount\",\"rule\":\"equals\",\"record\":\"refunds.create#amount\"}]}]}",
        "knowledge-missing|{\"knowledge\":[\"nothing\"]}",
        "circular-team|{\"type\":\"team\",\"team\":[{\"agent\":\"helper\",\"purpose\":\"helps\"}]}",
        "team-member-missing|{\"type\":\"team\",\"team\":[{\"agent\":\"ghost\",\"purpose\":\"helps\"}]}",
        "tool-not-shared|{\"type\":\"team\",\"team\":[{\"agent\":\"helper\",\"purpose\":\"helps\",\"tools\":[\"orders.get\"]}]}",
        "talk-partner-missing|{\"type\":\"team\",\"team\":[{\"agent\":\"helper\",\"purpose\":\"helps\",\"talks_to\":[\"ghost\"]}]}",
        "talk-partner-missing|{\"type\":\"team\",\"team\":[{\"agent\":\"helper\",\"purpose\":\"helps\",\"talks_to\":[\"helper\"]}]}",
        "two-skills-one-name|{\"skills\":[{\"name\":\"Refunds\",\"when\":\"a\",\"text\":\"b\"},{\"name\":\"refunds\",\"when\":\"a\",\"text\":\"b\"}]}",
        "skill-without-use|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"end\"}],\"skills\":[{\"name\":\"Refunds\",\"when\":\"a\",\"text\":\"b\"}]}",
        "missing-part|{\"type\":\"watcher\"}",
        "nothing-to-cite|{\"guardrails\":{\"output\":[\"must-cite-source\"]}}",
        "broken-step|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"model\"}]}",
        "unreachable-step|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"end\"},{\"id\":\"b\",\"kind\":\"end\"}]}",
        "step-loop|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"model\",\"next\":\"b\"},{\"id\":\"b\",\"kind\":\"model\",\"next\":\"a\"}]}",
        "broken-step|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"together\",\"next\":\"b\"},{\"id\":\"b\",\"kind\":\"end\"}]}",
        "broken-step|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"agent\",\"agent\":\"ghost\",\"prompt\":\"x\",\"next\":\"b\"},{\"id\":\"b\",\"kind\":\"end\"}]}",
        "unknown-value|{\"type\":\"workflow\",\"steps\":[{\"id\":\"a\",\"kind\":\"end\",\"answer\":\"{{steps.b.text}}\"}]}"
      })
  void eachPlantedMistakeIsNamed(String rule, String mistake) {
    assertThat(problems(mistake)).extracting(DesignProblem::rule).contains(rule);
  }

  @Test
  void manyBranchesThatJoinAgainAreCheckedQuickly() {
    StringBuilder steps = new StringBuilder();
    for (int index = 0; index < 59; index++) {
      int next = index + 1;
      steps
          .append(
              "{\"id\":\"s%d\",\"kind\":\"decision\",\"when\":{\"left\":1,\"is\":\"equal\",\"right\":1},"
                  .formatted(index))
          .append(
              "\"next\":\"s%d\",\"otherwise\":\"s%d\"},".formatted(next, Math.min(59, next + 1)));
    }
    String workflow =
        "{\"type\":\"workflow\",\"steps\":[" + steps + "{\"id\":\"s59\",\"kind\":\"end\"}]}";
    assertThat(problems(workflow)).isEmpty();
  }

  @Test
  void aRepeatMayGoBackAndATextMayReadTheLastRound() {
    assertThat(problems(repeat("write", "{{steps.judge.advice}}", "end"))).isEmpty();
    assertThat(problems(repeat("end", "", "end")))
        .extracting(DesignProblem::message)
        .containsExactly("The step again must go back to a step that comes before it.");
    assertThat(problems(repeat("write", "", "nowhere"))).hasSize(1);
  }

  @Test
  void anActionMayNotUseAValueThatOnlyALaterRoundHas() {
    String steps =
        """
        {"type":"workflow","tools":[{"name":"orders.get","autonomy":"act"}],"steps":[
          {"id":"read","kind":"tool","tool":"orders.get",
           "arguments":{"id":"{{steps.judge.text}}"},"next":"judge"},
          {"id":"judge","kind":"model","prompt":"Good?","next":"again"},
          {"id":"again","kind":"repeat","back_to":"read","next":"end","otherwise":"end",
           "when":{"left":"{{steps.judge.text}}","is":"equal","right":"yes"}},
          {"id":"end","kind":"end"}]}
        """;
    assertThat(problems(steps)).extracting(DesignProblem::rule).containsExactly("unknown-value");
  }

  @Test
  void aVoteNeedsAQuestionChoicesAndAgents() {
    String steps =
        """
        {"type":"workflow","team":[{"agent":"helper","purpose":"x"}],"steps":[
          {"id":"vote","kind":"vote",%s"calls":[
             {"name":"a","agent":"helper"},{"name":"b","agent":"helper"}],"next":"end"},
          {"id":"end","kind":"end"}]}
        """;
    String whole = "\"prompt\":\"Safe?\",\"choices\":[\"yes\",\"no\"],";
    assertThat(problems(steps.formatted(whole)))
        .extracting(DesignProblem::rule)
        .doesNotContain("broken-step");
    assertThat(problems(steps.formatted("\"need\":3,")))
        .filteredOn(problem -> problem.rule().equals("broken-step"))
        .hasSize(3);
  }

  private static String repeat(String backTo, String advice, String otherwise) {
    return """
    {"type":"workflow","steps":[
      {"id":"write","kind":"model","prompt":"Write. %s","next":"judge"},
      {"id":"judge","kind":"model","prompt":"Check {{steps.write.text}}",
       "fields":{"good":"yes_no","advice":"text"},"next":"again"},
      {"id":"again","kind":"repeat","back_to":"%s","times":3,"next":"end","otherwise":"%s",
       "when":{"left":"{{steps.judge.good}}","is":"equal","right":true}},
      {"id":"end","kind":"end"}]}
    """
        .formatted(advice, backTo, otherwise);
  }

  @Test
  void aSuggestedFixSolvesItsProblem() {
    JsonNode risky =
        spec(
            "{\"tools\":[{\"name\":\"refunds.create\",\"autonomy\":\"act\",\"approver\":\"role:manager\"}]}");
    DesignProblem problem = DesignRules.check(asSpec(risky), FACTS).getFirst();

    JsonNode fixed = SpecEditor.apply(risky, problem.fix());

    assertThat(DesignRules.check(asSpec(fixed), FACTS)).isEmpty();
  }

  private static List<DesignProblem> problems(String overrides) {
    return DesignRules.check(asSpec(spec(overrides)), FACTS);
  }

  private static JsonNode spec(String overrides) {
    ObjectNode spec = (ObjectNode) SpecJson.MAPPER.readTree(BASE);
    spec.setAll((ObjectNode) SpecJson.MAPPER.readTree(overrides));
    return spec;
  }

  private static AgentSpec asSpec(JsonNode json) {
    return SpecJson.MAPPER.treeToValue(json, AgentSpec.class);
  }

  private static ToolDescription tool(String name, ToolRisk risk) {
    return new ToolDescription(name, name, Map.of("type", "object"), risk, false);
  }

  private static AgentSpec helperThatCallsUsBack() {
    return asSpec(
        spec("{\"id\":\"helper\",\"team\":[{\"agent\":\"refund-maker\",\"purpose\":\"x\"}]}"));
  }

  private static final String BASE =
      """
      {"id":"refund-maker","name":"Refunds","type":"task","role":"Creates refunds",
       "model":{"tier":"balanced"},
       "limits":{"steps":12,"minutes":10,"tokens":40000,"cost":{"amount":20,"currency":"INR"}}}
      """;
}
