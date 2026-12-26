package com.provena.spec;

/**
 * How to do one kind of work. The agent sees only the name and when to use it, and reads the rest
 * when it needs it. So many skills do not make each prompt longer.
 *
 * @param when for which work the agent should read it
 * @param text the steps, what to watch out for, and how to know that the work is done
 */
public record Skill(String name, String when, String text) {}
