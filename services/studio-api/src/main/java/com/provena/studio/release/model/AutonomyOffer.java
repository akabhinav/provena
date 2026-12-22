package com.provena.studio.release.model;

import com.provena.spec.SpecChange;
import java.util.List;

/** People accepted almost everything this agent suggested, so it could do this alone. */
public record AutonomyOffer(String tool, String message, List<SpecChange> changes) {}
