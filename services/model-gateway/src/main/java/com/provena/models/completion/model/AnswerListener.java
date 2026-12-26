package com.provena.models.completion.model;

/** Hears an answer while the model still writes it. */
public interface AnswerListener {

  /** Nobody listens, so the provider sends the whole answer at once. */
  AnswerListener NOBODY =
      new AnswerListener() {
        @Override
        public void onText(String piece) {
          // Nobody listens.
        }

        @Override
        public void onStartAgain() {
          // Nobody listens.
        }
      };

  void onText(String piece);

  /** A provider broke off, and another one begins from the start. */
  void onStartAgain();
}
