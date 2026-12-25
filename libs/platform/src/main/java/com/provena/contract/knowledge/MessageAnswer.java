package com.provena.contract.knowledge;

/** What a played person says next. A person who is done says nothing more. */
public record MessageAnswer(boolean isDone, String message) {}
