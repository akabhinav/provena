package com.provena.models.completion.model;

/** The model that a call used, and whether the customer's own key paid for it. */
public record PaidModel(String id, String provider, boolean ownKey) {}
