package com.provena.platform.error;

/** What a caller sees when something goes wrong. */
public record ErrorResponse(String code, String message, String traceId) {}
