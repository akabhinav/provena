package com.provena.studio.tenant.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A new name for the company. Other companies see it in the marketplace. */
public record RenameCompany(@NotBlank @Size(max = 80) String name) {}
