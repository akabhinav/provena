package com.provena.sandbox.job.model;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** One container to start: the exact command, what it reads, and how long it may live. */
public record ContainerRun(
    String name, List<String> command, Map<String, String> secrets, String input, Duration limit) {}
