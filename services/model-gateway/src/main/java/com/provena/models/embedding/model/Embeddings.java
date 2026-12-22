package com.provena.models.embedding.model;

import java.util.List;

/** One vector per text, and the model that made them. Vectors of two models must never be mixed. */
public record Embeddings(String model, List<List<Double>> vectors) {}
