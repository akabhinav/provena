package com.provena.runtime.review.model;

/**
 * How often the judge and people say the same about a run.
 *
 * @param both runs that both have looked at
 * @param tooKind runs that the judge liked and people did not
 * @param tooStrict runs that people liked and the judge did not
 */
public record Agreement(int both, int tooKind, int tooStrict) {}
