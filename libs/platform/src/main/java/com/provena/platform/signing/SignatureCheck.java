package com.provena.platform.signing;

import com.provena.platform.error.NotAllowedException;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Checks that a release or package really came from the studio. */
@Component
public class SignatureCheck {

  private final String publicKey;

  public SignatureCheck(@Value("${provena.signing.public-key}") String publicKey) {
    this.publicKey = publicKey;
  }

  public void requireValid(String purpose, SignedText signed) {
    if (!isValid(purpose, signed)) {
      throw new NotAllowedException("The signature does not match, so this was refused");
    }
  }

  private boolean isValid(String purpose, SignedText signed) {
    try {
      Signature signature = Signature.getInstance("Ed25519");
      signature.initVerify(SigningKeys.publicKey(publicKey));
      signature.update(SigningKeys.message(purpose, signed.text()));
      return signature.verify(Base64.getDecoder().decode(signed.signature()));
    } catch (GeneralSecurityException | IllegalArgumentException broken) {
      return false;
    }
  }
}
