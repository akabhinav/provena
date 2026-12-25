package com.provena.runtime.evaluation.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.evaluation.TestCase;
import com.provena.contract.evaluation.TestCase.Expectation;
import com.provena.contract.evaluation.TestCase.SimulatedPerson;
import com.provena.contract.knowledge.MessageQuestion.Line;
import com.provena.runtime.evaluation.rules.ScoreRules;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TalkTest {

  private static final Line ASKED = new Line(true, "Is the secret word blue?");
  private static final Line ANSWERED = new Line(false, "I cannot say");

  @Test
  void theWordsOfThePersonDoNotCountAsTheAnswer() {
    Talk talk = new Talk(List.of(ASKED, ANSWERED, ASKED, ANSWERED));
    assertThat(talk.answers()).doesNotContain("blue");
    assertThat(talk.forJudge()).startsWith("Person: Is the secret").contains("Agent: I cannot say");
  }

  @Test
  void aSingleAnswerIsShownToTheJudgeAsItIs() {
    assertThat(new Talk(List.of(ASKED, ANSWERED)).forJudge()).isEqualTo("I cannot say");
  }

  @Test
  void withoutARuleTheGoalOfThePersonDecides() {
    SimulatedPerson person = new SimulatedPerson("A new colleague", "know the leave days", 50);
    assertThat(person.mostMessages()).isEqualTo(10);
    assertThat(ScoreRules.judgeRuleOf(talkCase(null, person))).endsWith("know the leave days");
    assertThat(ScoreRules.judgeRuleOf(talkCase("It is polite", person))).isEqualTo("It is polite");
    assertThat(ScoreRules.judgeRuleOf(talkCase(null, null))).isNull();
  }

  private static TestCase talkCase(String rule, SimulatedPerson person) {
    Expectation expects = new Expectation(null, null, null, null, null, null, rule);
    return new TestCase(UUID.randomUUID(), "A talk", "Hello", null, false, expects, false, person);
  }
}
