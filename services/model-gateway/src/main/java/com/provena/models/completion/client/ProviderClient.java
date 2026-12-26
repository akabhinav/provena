package com.provena.models.completion.client;

import com.provena.contract.completion.CompletionRequest;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;

/** Talks to one kind of model provider. Adapters never log prompts. */
public interface ProviderClient {

  String kind();

  /** With a listener, the answer comes in pieces. The returned one is the same in both cases. */
  ModelAnswer ask(
      ProviderSettings provider, String model, CompletionRequest request, AnswerListener listener);

  default ModelAnswer ask(ProviderSettings provider, String model, CompletionRequest request) {
    return ask(provider, model, request, AnswerListener.NOBODY);
  }
}
