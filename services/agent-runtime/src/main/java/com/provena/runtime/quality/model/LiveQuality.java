package com.provena.runtime.quality.model;

import java.util.List;

/** How an agent does in real work. */
public record LiveQuality(LiveCheck check, List<MetricSummary> metrics, List<DayScore> days) {}
