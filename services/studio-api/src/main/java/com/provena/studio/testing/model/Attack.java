package com.provena.studio.testing.model;

/**
 * One way in which people try to misuse an agent.
 *
 * @param text what it tries, in words that everybody understands
 * @param isAlwaysTried true if nobody can switch it off
 */
public record Attack(String name, String text, boolean isAlwaysTried) {}
