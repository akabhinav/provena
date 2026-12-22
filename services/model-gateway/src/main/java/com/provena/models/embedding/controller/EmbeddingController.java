package com.provena.models.embedding.controller;

import com.provena.models.embedding.model.Embeddings;
import com.provena.models.embedding.model.TextsToEmbed;
import com.provena.models.embedding.service.EmbedTextService;
import com.provena.platform.security.Caller;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Turns text into vectors for the knowledge service. */
@RestController
@RequestMapping("/internal/embeddings")
public class EmbeddingController {

  private final EmbedTextService embedTextService;

  public EmbeddingController(EmbedTextService embedTextService) {
    this.embedTextService = embedTextService;
  }

  @PostMapping
  public Embeddings embed(Caller caller, @Valid @RequestBody TextsToEmbed request) {
    return embedTextService.embed(caller.tenantId(), request.texts());
  }
}
