package com.provena.models.completion.rules;

import com.provena.contract.completion.CompletionRequest;
import com.provena.spec.SpecJson;
import org.jspecify.annotations.Nullable;

/**
 * Estimates tokens before a call. It rounds up, because returning tokens is better than
 * overspending.
 */
public final class TokenRules {

  private static final int LETTERS_PER_TOKEN = 3;
  private static final int TOKENS_PER_MESSAGE = 8;

  private TokenRules() {}

  public static long estimate(@Nullable String text) {
    return (text == null ? 0 : text.length()) / LETTERS_PER_TOKEN + TOKENS_PER_MESSAGE;
  }

  public static long estimate(CompletionRequest request) {
    long letters =
        SpecJson.write(request.messages()).length() + SpecJson.write(request.tools()).length();
    long input =
        letters / LETTERS_PER_TOKEN + (long) request.messages().size() * TOKENS_PER_MESSAGE;
    return input + request.maxOutputTokens();
  }
}
