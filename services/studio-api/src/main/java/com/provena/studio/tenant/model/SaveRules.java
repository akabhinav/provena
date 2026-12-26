package com.provena.studio.tenant.model;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** New rules for every agent. An empty text means that there are none. */
public record SaveRules(@NotNull @Size(max = 4000) String text) {}
