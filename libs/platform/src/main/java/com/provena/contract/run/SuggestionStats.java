package com.provena.contract.run;

/** How often people accepted what an agent suggested for one tool. */
public record SuggestionStats(String tool, int accepted, int changed, int rejected) {}
