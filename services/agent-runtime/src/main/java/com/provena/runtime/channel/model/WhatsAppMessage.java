package com.provena.runtime.channel.model;

import org.jspecify.annotations.Nullable;

/**
 * One message from WhatsApp. A person who hides their number still has the ID that WhatsApp gives
 * them for this company. Without a text, it was a picture, a voice message or something else.
 */
public record WhatsAppMessage(
    String messageId, String personId, String address, @Nullable String text) {}
