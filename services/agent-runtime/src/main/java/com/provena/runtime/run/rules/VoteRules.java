package com.provena.runtime.run.rules;

import com.provena.spec.FixedStep;
import com.provena.spec.StepCall;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Lets several agents answer one question. Plain code counts the votes, never a model. */
public final class VoteRules {

  private VoteRules() {}

  /** The same question for everybody, and for each agent the side that it should look at. */
  public static StepCall questionFor(FixedStep step, StepCall call) {
    String side = call.prompt() == null ? "" : "\n\nLook at it from this side: " + call.prompt();
    String question =
        step.prompt()
            + side
            + "\n\nThis is a vote. The first line of your answer must be exactly one of these:\n"
            + String.join("\n", step.choices())
            + "\nGive your reasons below it.";
    return new StepCall(call.name(), null, Map.of(), call.agent(), question);
  }

  /** What later steps can read. Without a clear winner, "winner" is empty and never a guess. */
  public static Map<String, Object> count(FixedStep step, Map<String, String> answers) {
    Map<String, Integer> votes = new LinkedHashMap<>();
    step.choices().forEach(choice -> votes.put(choice, 0));
    Map<String, Object> result = new LinkedHashMap<>();
    answers.forEach((name, answer) -> {
      Optional<String> choice = choiceIn(answer, step.choices());
      choice.ifPresent(chosen -> votes.merge(chosen, 1, Integer::sum));
      result.put(name, Map.of("choice", choice.orElse(""), "text", answer));
    });
    int most = votes.values().stream().max(Comparator.naturalOrder()).orElse(0);
    List<String> best =
        votes.keySet().stream().filter(choice -> votes.get(choice) == most).toList();
    boolean isClear = best.size() == 1 && most >= step.votesNeeded();
    result.put("winner", isClear ? best.getFirst() : "");
    result.put("votes", most);
    result.put("is_clear", isClear);
    result.put("counts", votes);
    return result;
  }

  /** Only the first line counts, so a choice that is named in the reasons is not a vote. */
  private static Optional<String> choiceIn(String answer, List<String> choices) {
    String first = plain(answer.strip().lines().findFirst().orElse(""));
    return choices.stream().filter(choice -> plain(choice).equals(first)).findFirst();
  }

  private static String plain(String text) {
    return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
  }
}
