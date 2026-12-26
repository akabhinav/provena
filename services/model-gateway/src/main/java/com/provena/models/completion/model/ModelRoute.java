package com.provena.models.completion.model;

import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;

/**
 * One way to reach a model: with the key of Provena, or with the customer's own. The line names who
 * shares its limits and its failures, so the broken key of one customer stops nobody else.
 */
public record ModelRoute(
    CatalogModel model, ProviderSettings provider, String line, boolean ownKey) {

  public PaidModel paid() {
    return new PaidModel(model.id(), model.provider(), ownKey);
  }
}
