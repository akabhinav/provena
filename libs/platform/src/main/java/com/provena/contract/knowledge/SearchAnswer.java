package com.provena.contract.knowledge;

import java.util.List;

/** Passages that the person may read, best first. An empty list means that nothing fits. */
public record SearchAnswer(List<Passage> passages) {

  public SearchAnswer {
    passages = passages == null ? List.of() : passages;
  }

  /** A piece of a document, with an ID that an answer can cite. */
  public record Passage(String id, String title, String link, String text, double score) {}
}
