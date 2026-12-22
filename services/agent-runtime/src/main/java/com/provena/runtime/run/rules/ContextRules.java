package com.provena.runtime.run.rules;

import com.provena.contract.completion.ChatMessage;
import java.util.ArrayList;
import java.util.List;

/** Keeps a long conversation within what a model can read. */
public final class ContextRules {

  private static final int MOST_CHARACTERS = 400_000;
  private static final int ALWAYS_KEPT = 10;
  private static final int SHORT_TEXT = 1_000;

  private ContextRules() {}

  /** Shortens the oldest tool results first. The task and the newest messages always stay whole. */
  public static List<ChatMessage> shorten(List<ChatMessage> messages) {
    List<ChatMessage> kept = new ArrayList<>(messages);
    long size = messages.stream().mapToLong(ContextRules::sizeOf).sum();
    for (int index = 1; index < kept.size() - ALWAYS_KEPT && size > MOST_CHARACTERS; index++) {
      ChatMessage message = kept.get(index);
      if (message.role() == ChatMessage.Role.TOOL && sizeOf(message) > SHORT_TEXT) {
        size -= sizeOf(message) - SHORT_TEXT;
        kept.set(index, shortenOne(message));
      }
    }
    return kept;
  }

  private static ChatMessage shortenOne(ChatMessage message) {
    String text =
        message.text().substring(0, SHORT_TEXT)
            + "\n[The rest was removed to save space. Call the tool again if you need it.]";
    return new ChatMessage(message.role(), text, message.toolRequests(), message.answersRequest());
  }

  private static long sizeOf(ChatMessage message) {
    return message.text() == null ? 0 : message.text().length();
  }
}
