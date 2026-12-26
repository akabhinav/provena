package com.provena.runtime.channel.model;

import java.util.List;

/** What the chat window shows, and the websites that may show it. */
public record ChatWindow(String title, List<String> sites) {}
