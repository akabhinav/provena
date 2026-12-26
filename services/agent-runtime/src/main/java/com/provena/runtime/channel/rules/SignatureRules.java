package com.provena.runtime.channel.rules;

import com.provena.platform.error.NotAllowedException;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.OutsideEvent;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.Nullable;

/** Checks that an event really comes from the app that knows our secret. */
public final class SignatureRules {

  private static final Duration OLDEST = Duration.ofMinutes(5);

  private SignatureRules() {}

  /** The time is part of the signed text, so an old event cannot be sent again later. */
  public static void requireValid(
      Channel.Kind kind, String secret, OutsideEvent event, Instant now) {
    if (kind == Channel.Kind.WHATSAPP) {
      // Meta signs no time. A message that comes twice has the same ID, so it still counts once.
      requireSame("sha256=" + sign(secret, event.body()), event.signature());
      return;
    }
    if (event.time() == null || event.signature() == null) {
      throw new NotAllowedException("The signature is missing");
    }
    if (!isRecent(event.time(), now)) {
      throw new NotAllowedException("This event is too old");
    }
    String expected =
        kind == Channel.Kind.SLACK
            ? "v0=" + sign(secret, "v0:" + event.time() + ":" + event.body())
            : "sha256=" + sign(secret, signedText(event));
    requireSame(expected, event.signature());
  }

  /** This comparison always takes the same time, so nobody can guess a signature by letters. */
  private static void requireSame(String expected, @Nullable String signature) {
    if (signature == null || !MessageDigest.isEqual(bytes(expected), bytes(signature))) {
      throw new NotAllowedException("The signature is wrong");
    }
  }

  /** An event ID is signed too. Otherwise a copy with another ID would count as a new event. */
  private static String signedText(OutsideEvent event) {
    String id = event.eventId() == null ? "" : event.eventId() + ".";
    return event.time() + "." + id + event.body();
  }

  public static String sign(String secret, String text) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(bytes(secret), "HmacSHA256"));
      return HexFormat.of().formatHex(mac.doFinal(bytes(text)));
    } catch (GeneralSecurityException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  private static boolean isRecent(String time, Instant now) {
    try {
      Duration age = Duration.between(Instant.ofEpochSecond(Long.parseLong(time)), now);
      return age.abs().compareTo(OLDEST) <= 0;
    } catch (NumberFormatException | DateTimeException notATime) {
      return false;
    }
  }

  private static byte[] bytes(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }
}
