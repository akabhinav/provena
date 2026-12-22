package com.provena.studio.marketplace.model;

import com.provena.studio.marketplace.model.AgentPackage.Status;
import jakarta.validation.constraints.NotNull;

/** The decision of our own review team about a package. */
public record ReviewPackage(AgentPackage.@NotNull Status status) {}
