package com.provena.runtime.run.rules;

import com.provena.contract.completion.ChatMessage;
import com.provena.spec.AgentSpec;
import com.provena.spec.Guardrails;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Checks an answer before anybody sees it. */
public final class OutputRules {

  private static final Pattern SOURCE = Pattern.compile("\\[source:\\s*([^\\]]+)]");
  private static final Pattern PASSAGE = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

  private OutputRules() {}

  /** Returns what is wrong with the answer, in words that the model can act on. */
  public static Optional<String> problemIn(
      AgentSpec spec, String answer, List<ChatMessage> messages) {
    if (answer.isBlank()) {
      return Optional.of("Your answer was empty. Write the answer for the person.");
    }
    if (!spec.guardrails().output().contains(Guardrails.MUST_CITE_SOURCE)) {
      return Optional.empty();
    }
    Set<String> known = passagesIn(messages);
    Set<String> cited =
        SOURCE
            .matcher(answer)
            .results()
            .map(found -> found.group(1).strip())
            .collect(Collectors.toSet());
    if (cited.isEmpty() && !known.isEmpty()) {
      return Optional.of("Your answer has no source. Put [source: ID] after each fact.");
    }
    List<String> invented =
        cited.stream().filter(source -> !known.contains(source)).sorted().toList();
    return invented.isEmpty()
        ? Optional.empty()
        : Optional.of(
            "These sources do not exist: "
                + String.join(", ", invented)
                + ". Cite only what you found.");
  }

  public static String clean(AgentSpec spec, String answer) {
    return spec.guardrails().output().contains(Guardrails.NO_PERSONAL_DATA)
        ? PersonalData.mask(answer)
        : answer;
  }

  private static Set<String> passagesIn(List<ChatMessage> messages) {
    return messages.stream()
        .filter(message -> message.role() == ChatMessage.Role.TOOL && message.text() != null)
        .flatMap(message -> PASSAGE.matcher(message.text()).results())
        .map(found -> found.group(1))
        .collect(Collectors.toSet());
  }
}
