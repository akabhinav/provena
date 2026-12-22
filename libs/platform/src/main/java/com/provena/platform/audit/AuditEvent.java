package com.provena.platform.audit;

import java.time.Instant;
import java.util.Map;

/** One thing that somebody did, for the permanent record. */
public record AuditEvent(
    Instant happenedAt, String actor, String action, String subject, Map<String, Object> details) {}
