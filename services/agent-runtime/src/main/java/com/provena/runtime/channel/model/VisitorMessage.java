package com.provena.runtime.channel.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** What a visitor of a website writes. The message ID makes a repeated click harmless. */
public record VisitorMessage(
    @NotNull UUID messageId, @NotNull UUID talkId, @NotBlank @Size(max = 4_000) String text) {}
