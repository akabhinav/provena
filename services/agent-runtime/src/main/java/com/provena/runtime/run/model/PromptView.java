package com.provena.runtime.run.model;

import java.util.List;

/**
 * Word for word what a model reads before each task.
 *
 * @param tokens a rough count, because each model counts in its own way
 */
public record PromptView(String text, List<Part> tools, long tokens) {

  /** A tool that the model hears about, and how much of the prompt it takes. */
  public record Part(String name, String description, long tokens) {}
}
