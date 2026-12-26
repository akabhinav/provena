package com.provena.contract.completion;

import org.jspecify.annotations.Nullable;

/**
 * One line of an answer that is still being written. Exactly one field is set: more text, a new
 * start, the whole answer as the last line, or what went wrong.
 */
public record AnswerPiece(
    @Nullable String text,
    @Nullable Boolean startsAgain,
    @Nullable CompletionResponse whole,
    @Nullable Failure failure) {

  /** What an answer in one piece would have said with its status. */
  public record Failure(int status, String code, String message) {}

  public static AnswerPiece of(String text) {
    return new AnswerPiece(text, null, null, null);
  }

  public static AnswerPiece again() {
    return new AnswerPiece(null, true, null, null);
  }

  public static AnswerPiece last(CompletionResponse whole) {
    return new AnswerPiece(null, null, whole, null);
  }

  public static AnswerPiece failed(int status, String code, String message) {
    return new AnswerPiece(null, null, null, new Failure(status, code, message));
  }
}
