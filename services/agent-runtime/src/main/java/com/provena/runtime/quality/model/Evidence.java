package com.provena.runtime.quality.model;

/**
 * What the judge reads about one run, or about a whole talk.
 *
 * @param input what the person wanted
 * @param work what the agent did, step by step
 * @param answer what the agent said. In a talk it holds both sides.
 */
public record Evidence(String input, String work, String answer) {}
