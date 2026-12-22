package com.provena.release.service;

import com.provena.release.model.Deployment;
import com.provena.spec.AgentBundle;
import java.util.UUID;

/** Tells other parts of the service that an agent's live version or mode has changed. */
public record AgentDeployed(UUID tenantId, AgentBundle bundle, Deployment deployment) {}
