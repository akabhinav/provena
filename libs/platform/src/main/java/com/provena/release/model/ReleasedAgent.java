package com.provena.release.model;

import com.provena.spec.AgentBundle;

/** A tested version as this service knows it: the exact bundle, and how it may run. */
public record ReleasedAgent(AgentBundle bundle, boolean isApprovedForLive) {}
