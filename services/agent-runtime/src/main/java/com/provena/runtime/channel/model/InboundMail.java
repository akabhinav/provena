package com.provena.runtime.channel.model;

/** An email, as a mail provider passes it on. */
public record InboundMail(String messageId, String from, String subject, String text) {}
