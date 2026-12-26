package com.provena.runtime.run.rules;

import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.RunPlan;
import com.provena.spec.AgentSpec;
import com.provena.spec.Guardrails;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decides what people may see of an answer that is not finished. */
public final class DraftRules {

  /** A sentence is over when a space follows its end, so "3.5" or an address is never cut. */
  private static final Pattern END_OF_SENTENCE = Pattern.compile("[.!?](?=\\s)|\\n");

  private DraftRules() {}

  /**
   * Only a colleague who waits in a talk sees drafts. An answer that must be checked, or must name
   * its sources, is read as a whole first.
   */
  public static boolean mayShow(ModelAsk ask, AgentSpec spec) {
    RunPlan plan = ask.plan();
    return ask.prompt() == null
        && plan.conversationId() != null
        && plan.isForUser()
        && !plan.caller().userId().startsWith(RunPlan.VISITOR)
        && !spec.guardrails().checksAnswers()
        && !spec.guardrails().output().contains(Guardrails.MUST_CITE_SOURCE);
  }

  /** How many letters may go out. Personal data is found only in whole sentences. */
  public static int readyIn(AgentSpec spec, CharSequence text) {
    if (!spec.guardrails().output().contains(Guardrails.NO_PERSONAL_DATA)) {
      return text.length();
    }
    Matcher end = END_OF_SENTENCE.matcher(text);
    int ready = 0;
    while (end.find()) {
      ready = end.end();
    }
    return ready;
  }
}
