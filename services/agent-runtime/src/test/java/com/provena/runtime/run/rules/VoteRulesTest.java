package com.provena.runtime.run.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.spec.FixedStep;
import com.provena.spec.SpecJson;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A vote has a winner only if enough agents really chose it. */
class VoteRulesTest {

  private static final FixedStep STEP = step("");

  @Test
  void moreThanHalfOfAllAgentsWins() {
    Map<String, Object> result = VoteRules.count(STEP, answers("Yes", "**yes.**\nFine", "No"));

    assertThat(result).containsEntry("winner", "Yes").containsEntry("votes", 2);
    assertThat(result).containsEntry("is_clear", true);
    assertThat(result.get("c")).isEqualTo(Map.of("choice", "No", "text", "No"));
  }

  @Test
  void anAgentThatDoesNotAnswerStillCountsForTheLimit() {
    Map<String, Object> result = VoteRules.count(STEP, answers("Yes", "I am not sure"));

    assertThat(result).containsEntry("winner", "").containsEntry("is_clear", false);
  }

  @Test
  void aTieHasNoWinnerEvenIfFewVotesAreEnough() {
    assertThat(VoteRules.count(step(",\"need\":1"), answers("Yes", "No")))
        .containsEntry("winner", "");
    assertThat(VoteRules.count(step(",\"need\":3"), answers("Yes", "Yes", "No")))
        .containsEntry("winner", "");
  }

  @Test
  void aChoiceInTheReasonsIsNotAVote() {
    assertThat(VoteRules.count(STEP, answers("Hard to say\nYes", "Not yes", "Yes or no")))
        .containsEntry("votes", 0);
  }

  @Test
  void eachAgentGetsTheQuestionTheChoicesAndItsOwnSide() {
    String question = VoteRules.questionFor(STEP, STEP.calls().getFirst()).prompt();

    assertThat(question).startsWith("Is it safe?").contains("the money").contains("\nYes\nNo\n");
  }

  private static Map<String, String> answers(String... texts) {
    Map<String, String> answers = new LinkedHashMap<>();
    for (int index = 0; index < texts.length; index++) {
      answers.put(String.valueOf((char) ('a' + index)), texts[index]);
    }
    return answers;
  }

  private static FixedStep step(String more) {
    return SpecJson.read(
        """
        {"id":"vote","kind":"vote","prompt":"Is it safe?","choices":["Yes","No"]%s,
         "calls":[{"name":"a","agent":"x","prompt":"the money"},{"name":"b","agent":"x"},
                  {"name":"c","agent":"x"}]}
        """
            .formatted(more),
        FixedStep.class);
  }
}
