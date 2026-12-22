package com.provena.runtime.notice.model;

/** A short message to people. The path leads to the right page in the studio. */
public record Notice(String title, String text, String path) {}
