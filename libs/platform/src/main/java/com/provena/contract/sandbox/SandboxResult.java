package com.provena.contract.sandbox;

/** What came out of a sandbox. */
public record SandboxResult(
    boolean isFinished, String output, String errors, int exitCode, String reason) {}
