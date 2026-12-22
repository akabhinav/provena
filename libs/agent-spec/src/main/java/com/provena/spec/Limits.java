package com.provena.spec;

/** The hard stops of a run. Reaching any one of them ends the run. */
public record Limits(int steps, int minutes, long tokens, Money cost) {}
