package com.provena.runtime.quality.model;

import java.time.LocalDate;

/** The average of one metric on one day. */
public record DayScore(LocalDate day, String metric, double average, int runs) {}
