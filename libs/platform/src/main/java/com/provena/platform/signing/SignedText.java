package com.provena.platform.signing;

/** Text with a signature. Nobody can change the text without breaking the signature. */
public record SignedText(String text, String signature) {}
