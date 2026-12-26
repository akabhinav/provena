package com.provena.studio.tenant.model;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** What a person may do from now on, and if they may sign in at all. */
public record ChangePerson(@NotNull @Size(max = 10) List<String> roles, boolean isActive) {}
