package com.provena.runtime.channel.model;

/** Before Meta sends messages, it asks once if this address is really ours. */
public record WhatsAppCheck(String mode, String token, String challenge) {}
