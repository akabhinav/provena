package com.provena.runtime.quality.model;

/** The average of the newest measured runs of one version. */
public record RecentScore(String metric, double average, int runs) {}
