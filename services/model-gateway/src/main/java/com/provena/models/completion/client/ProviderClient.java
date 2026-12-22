package com.provena.models.completion.client;

import com.provena.contract.completion.CompletionRequest;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;

/** Talks to one kind of model provider. Adapters never log prompts. */
public interface ProviderClient {

  String kind();

  ModelAnswer ask(ProviderSettings provider, String model, CompletionRequest request);
}
