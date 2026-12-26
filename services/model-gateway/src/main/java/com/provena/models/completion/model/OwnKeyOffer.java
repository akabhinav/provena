package com.provena.models.completion.model;

import com.provena.spec.ModelTier;
import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A provider that a customer may bring a key for, and the models it brings. The ending of a saved
 * key tells people which one it is. The key itself never leaves the gateway.
 */
public record OwnKeyOffer(
    String provider,
    String title,
    Map<ModelTier, String> models,
    @Nullable String ending,
    @Nullable Instant addedAt) {}
