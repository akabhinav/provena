package com.provena.runtime.memory.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.runtime.memory.model.MemoryView;
import com.provena.runtime.run.rules.PromptRules;
import com.provena.spec.Memory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** Decides what an agent may keep, and what of it helps with a task. */
public final class MemoryRules {

  public static final String SAVE = "memory.save";
  public static final String SEARCH = "memory.search";
  public static final String FORGET = "memory.forget";
  public static final int MOST_KEPT = 300;
  public static final int MOST_CASES = 200;
  public static final int LONGEST = 1_000;

  private static final Set<String> TOOLS = Set.of(SAVE, SEARCH, FORGET);
  private static final int MOST_AT_START = 12;
  private static final int MOST_FOUND = 10;
  private static final int SHORTEST_WORD = 3;
  private static final Map<Memory.Kind, String> MEANINGS =
      Map.of(
          Memory.Kind.FACTS, "facts: something that is true and will still be true next time",
          Memory.Kind.LESSONS, "lessons: how to do this work better next time",
          Memory.Kind.PEOPLE, "people: what the person you talk to likes or needs");

  private MemoryRules() {}

  public static boolean isMemoryTool(String tool) {
    return TOOLS.contains(tool);
  }

  public static List<ToolOffer> offers(Memory memory) {
    List<ToolOffer> offers = new ArrayList<>();
    if (!memory.savedByAgent().isEmpty()) {
      offers.add(saveOffer(memory));
      offers.add(
          new ToolOffer(
              FORGET,
              "Deletes one of your memories, because it is wrong or out of date.",
              schema(Map.of("memory_id", text("The ID that " + SEARCH + " gave")))));
    }
    offers.add(
        new ToolOffer(
            SEARCH,
            "Looks for something that you remember from earlier work.",
            schema(Map.of("query", text("What to look for")))));
    return offers;
  }

  /** Why this cannot be kept, or nothing if it can. */
  public static Optional<String> refusal(
      Memory memory, Memory.@Nullable Kind kind, String text, boolean isForPerson) {
    if (kind == null || !memory.savedByAgent().contains(kind)) {
      return Optional.of("Choose one of these kinds: " + namesOf(memory));
    }
    if (text.isBlank() || text.length() > LONGEST) {
      return Optional.of("A memory needs a text of at most " + LONGEST + " characters");
    }
    return kind == Memory.Kind.PEOPLE && !isForPerson
        ? Optional.of("No person takes part here, so there is nobody to remember")
        : Optional.empty();
  }

  public static Memory.@Nullable Kind kindOf(@Nullable Object name) {
    return Arrays.stream(Memory.Kind.values())
        .filter(kind -> kind.name().equalsIgnoreCase(String.valueOf(name)))
        .findFirst()
        .orElse(null);
  }

  /** The ones that share words with the question, best first. */
  public static List<MemoryView> search(List<MemoryView> all, String question) {
    ToDoubleFunction<MemoryView> likeness = likenessTo(question, all);
    return all.stream()
        .filter(memory -> likeness.applyAsDouble(memory) > 0)
        .sorted(bestFirst(likeness))
        .limit(MOST_FOUND)
        .toList();
  }

  /** What an agent knows from the start. An old case is there only if it is like this task. */
  public static List<MemoryView> forTask(List<MemoryView> all, String task) {
    ToDoubleFunction<MemoryView> likeness = likenessTo(task, all);
    return all.stream()
        .filter(memory -> memory.kind() != Memory.Kind.CASES || likeness.applyAsDouble(memory) > 0)
        .sorted(bestFirst(likeness))
        .limit(MOST_AT_START)
        .toList();
  }

  /** What nobody has confirmed gets a frame, so that a trick cannot live on in the memory. */
  public static String introduce(List<MemoryView> memories) {
    StringBuilder text = new StringBuilder("What you remember from earlier work:\n");
    text.append(linesOf(memories.stream().filter(MemoryView::isTrusted).toList()));
    List<MemoryView> open = memories.stream().filter(memory -> !memory.isTrusted()).toList();
    if (!open.isEmpty()) {
      text.append("\nNobody has confirmed these yet:\n");
      text.append(PromptRules.frameOutsideText(linesOf(open)));
    }
    return text.append("\nThe records in the tools are newer. If they differ, they are right.")
        .toString();
  }

  public static String caseText(String task, String ending, String answer) {
    return "Task: "
        + shorten(task, LONGEST / 3)
        + "\n"
        + ending
        + ": "
        + shorten(answer, LONGEST / 2);
  }

  private static ToolOffer saveOffer(Memory memory) {
    String about = memory.about() == null ? "" : " Worth keeping here: " + memory.about();
    String kinds =
        memory.savedByAgent().stream().map(MEANINGS::get).collect(Collectors.joining("\n"));
    List<String> names = memory.savedByAgent().stream().map(MemoryRules::nameOf).toList();
    return new ToolOffer(
        SAVE,
        "Keeps something for your next runs. Save only what helps later, never a password or a"
            + " number that changes."
            + about
            + "\nKinds:\n"
            + kinds,
        schema(
            Map.of(
                "kind", Map.of("type", "string", "enum", names),
                "text", text("One thing, in one or two sentences that make sense alone"))));
  }

  private static Comparator<MemoryView> bestFirst(ToDoubleFunction<MemoryView> likeness) {
    return Comparator.comparingDouble(likeness).thenComparing(MemoryView::createdAt).reversed();
  }

  /** A rare word, such as the name of a customer, says more than one that is in every memory. */
  private static ToDoubleFunction<MemoryView> likenessTo(String question, List<MemoryView> all) {
    Set<String> asked = wordsIn(question);
    Map<UUID, Set<String>> shared = new HashMap<>();
    Map<String, Integer> howOften = new HashMap<>();
    for (MemoryView memory : all) {
      Set<String> words = wordsIn(memory.text());
      words.retainAll(asked);
      words.forEach(word -> howOften.merge(word, 1, Integer::sum));
      shared.put(memory.memoryId(), words);
    }
    return memory ->
        shared.get(memory.memoryId()).stream().mapToDouble(word -> 1.0 / howOften.get(word)).sum();
  }

  private static Set<String> wordsIn(String text) {
    return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
        .filter(word -> word.length() >= SHORTEST_WORD)
        .collect(Collectors.toCollection(HashSet::new));
  }

  private static String linesOf(List<MemoryView> memories) {
    return memories.stream()
        .map(memory -> "- (" + nameOf(memory.kind()) + ") " + memory.text() + "\n")
        .collect(Collectors.joining());
  }

  private static String namesOf(Memory memory) {
    return memory.savedByAgent().stream()
        .map(MemoryRules::nameOf)
        .collect(Collectors.joining(", "));
  }

  private static String nameOf(Memory.Kind kind) {
    return kind.name().toLowerCase(Locale.ROOT);
  }

  private static String shorten(String text, int most) {
    return text.length() <= most ? text : text.substring(0, most - 1) + "…";
  }

  private static Map<String, Object> text(String description) {
    return Map.of("type", "string", "description", description);
  }

  private static Map<String, Object> schema(Map<String, Object> fields) {
    return Map.of("type", "object", "properties", fields, "required", List.copyOf(fields.keySet()));
  }
}
