package com.provena.tools.connection.rules;

import com.provena.platform.error.InvalidRequestException;
import com.provena.tools.connection.model.SignInPlace;
import com.provena.tools.connection.model.SignInReturn;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.web.util.UriComponentsBuilder;

/** The rules of signing in to apps (OAuth 2.1), as the Model Context Protocol asks for them. */
public final class SignInRules {

  private static final Pattern PART = Pattern.compile("(\\w+)=\"([^\"]*)\"");

  private SignInRules() {}

  /** The page of the app, with everything that it has to know about us. */
  public static String pageOf(SignInPlace place, String back, String state, String proof) {
    UriComponentsBuilder page =
        UriComponentsBuilder.fromUriString(place.signInUrl())
            .queryParam("response_type", "code")
            .queryParam("client_id", "{clientId}")
            .queryParam("redirect_uri", "{back}")
            .queryParam("state", state)
            .queryParam("code_challenge", hash(proof))
            .queryParam("code_challenge_method", "S256");
    if (place.scope() != null) {
      page.queryParam("scope", "{scope}");
    }
    if (place.resource() != null) {
      page.queryParam("resource", "{resource}");
    }
    Map<String, String> values = new HashMap<>();
    values.put("clientId", place.clientId());
    values.put("back", back);
    values.put("scope", place.scope());
    values.put("resource", place.resource());
    return page.encode().buildAndExpand(values).toUriString();
  }

  /**
   * Another server could send the person back to us, to get a code that is not for it. So the
   * answer has to come from the server where the person went. This comes before everything else.
   */
  public static String codeIn(SignInReturn answer, SignInPlace place) {
    boolean isMissing = answer.iss() == null && place.namesIssuer();
    boolean isOther = answer.iss() != null && !answer.iss().equals(place.issuer());
    if (isMissing || (isOther && place.issuer() != null)) {
      throw new InvalidRequestException("This answer did not come from the app that you chose");
    }
    if (answer.code() == null) {
      boolean saidNo = "access_denied".equals(answer.error());
      throw new InvalidRequestException(
          saidNo
              ? "You said no at the app, so nothing was connected"
              : "The app did not sign you in");
    }
    return answer.code();
  }

  /** Reads one value of the header with which an app says that it wants a sign-in. */
  public static Optional<String> partOf(@Nullable String header, String name) {
    if (header == null) {
      return Optional.empty();
    }
    Matcher part = PART.matcher(header);
    while (part.find()) {
      if (part.group(1).equals(name)) {
        return Optional.of(part.group(2));
      }
    }
    return Optional.empty();
  }

  public static String hash(String text) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
