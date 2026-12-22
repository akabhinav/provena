package com.provena.spec;

import org.jspecify.annotations.Nullable;

/** When a watcher wakes up, and what it looks for. */
public record Watch(String schedule, @Nullable String instruction) {}
