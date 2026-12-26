package com.provena.runtime.run.service;

import com.provena.contract.completion.ToolOffer;
import com.provena.platform.error.InvalidRequestException;
import com.provena.runtime.run.model.PromptQuestion;
import com.provena.runtime.run.model.PromptView;
import com.provena.runtime.run.rules.PromptRules;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.SpecJson;
import com.provena.spec.SpecSchema;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Shows the prompt of a design. The same code writes it as in a real run, so it cannot differ. */
@Service
public class ShowPromptService {

  private static final int LETTERS_IN_A_TOKEN = 4;

  public PromptView show(PromptQuestion question) {
    if (!SpecSchema.problemsIn(question.spec()).isEmpty()) {
      throw new InvalidRequestException("Fix the design first, then its prompt can be shown");
    }
    AgentSpec spec = SpecJson.MAPPER.treeToValue(question.spec(), AgentSpec.class);
    AgentBundle bundle =
        new AgentBundle(new UUID(0, 0), 0, spec, question.tools(), question.companyRules());
    String text = PromptRules.systemPrompt(bundle, spec.rollout().startIn());
    List<PromptView.Part> tools =
        PromptRules.toolsFor(bundle, null).stream().map(ShowPromptService::part).toList();
    long tokens = tokensIn(text) + tools.stream().mapToLong(PromptView.Part::tokens).sum();
    return new PromptView(text, tools, tokens);
  }

  private static PromptView.Part part(ToolOffer offer) {
    return new PromptView.Part(offer.name(), offer.description(), tokensIn(SpecJson.write(offer)));
  }

  private static long tokensIn(String text) {
    return Math.ceilDiv(text.length(), LETTERS_IN_A_TOKEN);
  }
}
