package com.provena.runtime.privacy.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The person whose data shall be erased. */
public record ErasePerson(@NotBlank @Size(max = 200) String userId) {}
