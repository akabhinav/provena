package com.provena.platform.signing;

import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Base64;

/** Signs releases and packages. Only the studio holds the private key. */
public class TextSigner {

  private final PrivateKey privateKey;

  public TextSigner(String base64Key) {
    this.privateKey = SigningKeys.privateKey(base64Key);
  }

  /** The purpose is signed too, so a test release cannot pass as a live one. */
  public SignedText sign(String purpose, String text) {
    try {
      Signature signature = Signature.getInstance("Ed25519");
      signature.initSign(privateKey);
      signature.update(SigningKeys.message(purpose, text));
      return new SignedText(text, Base64.getEncoder().encodeToString(signature.sign()));
    } catch (GeneralSecurityException error) {
      throw new IllegalStateException(error);
    }
  }
}
