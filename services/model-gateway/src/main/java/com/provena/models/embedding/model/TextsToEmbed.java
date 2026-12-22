package com.provena.models.embedding.model;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** A batch of passages. */
public record TextsToEmbed(@NotEmpty @Size(max = 128) List<String> texts) {}
