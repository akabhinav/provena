package com.provena.tools.connection.service;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.secret.SecretBox;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.NewConnection;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Checks an app's addresses and locks its secret before anything is saved. */
@Component
public class AppSafety {

  private final OutsideAddressCheck addressCheck;
  private final SecretBox secretBox;

  public AppSafety(OutsideAddressCheck addressCheck, SecretBox secretBox) {
    this.addressCheck = addressCheck;
    this.secretBox = secretBox;
  }

  public void requireSafe(NewConnection request) {
    if (request.kind() == Connection.Kind.SANDBOX) {
      return;
    }
    addressCheck.requireOutside(URI.create(request.address()));
    if (request.login().tokenUrl() != null) {
      addressCheck.requireOutside(URI.create(request.login().tokenUrl()));
    }
    boolean needsSecret = request.login().method() != Connection.Login.Method.NONE;
    if (needsSecret && request.secret() == null) {
      throw new InvalidRequestException("Enter the secret for this way of signing in");
    }
  }

  public byte @Nullable [] lock(UUID tenantId, @Nullable String secret) {
    return secret == null ? null : secretBox.lockText(tenantId, secret);
  }
}
