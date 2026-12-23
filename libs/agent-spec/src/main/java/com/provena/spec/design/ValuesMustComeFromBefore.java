package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.Condition;
import com.provena.spec.FixedStep;
import com.provena.spec.Places;
import com.provena.spec.StepCall;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A step may use only the input and the results of steps that can run before it. In a repeat, a
 * model or an agent may also read what came out of the last round. There is nothing yet in the
 * first round, which is fine in a text, but not in an action.
 */
final class ValuesMustComeFromBefore implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    StepMap map = new StepMap(spec.steps());
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.steps().size(); index++) {
      FixedStep step = spec.steps().get(index);
      String path = "/steps/" + index;
      placesIn(step).stream()
          .map(place -> problemWith(place, step, map))
          .flatMap(Optional::stream)
          .forEach(text -> problems.add(DesignProblem.withoutFix("unknown-value", text, path)));
    }
    return problems;
  }

  private Optional<String> problemWith(String place, FixedStep step, StepMap map) {
    String[] parts = place.split("\\.");
    boolean isKnown =
        switch (parts[0]) {
          case "input" -> true;
          case "item" -> step.kind() == FixedStep.Kind.EACH;
          case "steps" ->
              parts.length > 1
                  && (map.canComeBefore(parts[1], step.id())
                      || readsTexts(step) && map.canComeInAnEarlierRound(parts[1], step.id()));
          default -> false;
        };
    return isKnown
        ? Optional.empty()
        : Optional.of(
            "The step " + step.id() + " uses {{" + place + "}}, but no step before it gives that.");
  }

  private boolean readsTexts(FixedStep step) {
    return switch (step.kind()) {
      case MODEL, AGENT, VOTE -> true;
      case TOGETHER -> step.calls().stream().allMatch(StepCall::isForAgent);
      default -> false;
    };
  }

  private Set<String> placesIn(FixedStep step) {
    Set<String> places = new LinkedHashSet<>();
    step.allCalls()
        .forEach(call -> {
          places.addAll(Places.in(call.arguments()));
          places.addAll(Places.in(call.prompt()));
        });
    places.addAll(Places.in(step.prompt()));
    places.addAll(Places.in(step.answer()));
    places.addAll(Places.in(step.items()));
    places.addAll(Places.in(step.minutes()));
    addPlaces(step.when(), places);
    return places;
  }

  private void addPlaces(Condition condition, Set<String> places) {
    if (condition == null) {
      return;
    }
    places.addAll(Places.in(condition.left()));
    places.addAll(Places.in(condition.right()));
    condition.all().forEach(part -> addPlaces(part, places));
    condition.any().forEach(part -> addPlaces(part, places));
  }
}
