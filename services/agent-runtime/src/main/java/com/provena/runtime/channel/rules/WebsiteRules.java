package com.provena.runtime.channel.rules;

import com.provena.platform.error.InvalidRequestException;
import com.provena.runtime.channel.model.VisitorAnswer;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Decides which websites may show the chat, and who a visitor is. */
public final class WebsiteRules {

  /** One name of a website, and nothing that a browser could read as a second rule. */
  private static final Pattern SITE =
      Pattern.compile("https?://(\\*\\.)?[a-z0-9-]+(\\.[a-z0-9-]+)*(:\\d{1,5})?");

  private static final Pattern VISITOR_KEY = Pattern.compile("[0-9a-f]{64}");

  /** The marks that lead our own people to the paragraph of a document. */
  private static final Pattern SOURCE = Pattern.compile("\\s*\\[source: [^\\]]{1,200}\\]");

  private WebsiteRules() {}

  /** Visitors cannot open our documents, so the marks would only confuse them. */
  public static String withoutSources(String answer) {
    return SOURCE.matcher(answer).replaceAll("");
  }

  public static List<String> cleanSites(List<String> written) {
    List<String> sites = written.stream().map(WebsiteRules::cleanSite).distinct().toList();
    if (sites.isEmpty()) {
      throw new InvalidRequestException("Name at least one website that may show the chat");
    }
    return sites;
  }

  /**
   * The browser of a visitor keeps a long random key. Only its fingerprint is stored, so nobody who
   * reads our records can take the place of the visitor.
   */
  public static String visitorOf(UUID channelId, String key) {
    if (!VISITOR_KEY.matcher(key).matches()) {
      throw new InvalidRequestException("The visitor has no key");
    }
    return RunPlan.VISITOR + fingerprint(channelId + ":" + key).substring(0, 32);
  }

  /** Two visitors who send the same ID still have two talks. */
  public static UUID talkOf(String visitor, UUID talkId) {
    return UUID.nameUUIDFromBytes((visitor + ":" + talkId).getBytes(StandardCharsets.UTF_8));
  }

  public static VisitorAnswer.State stateOf(RunStatus status) {
    return switch (status) {
      case FINISHED -> VisitorAnswer.State.ANSWERED;
      case WAITING -> VisitorAnswer.State.ASKING_A_PERSON;
      default -> status.isOver() ? VisitorAnswer.State.NO_ANSWER : VisitorAnswer.State.WORKING;
    };
  }

  private static String cleanSite(String written) {
    String site = written.strip().toLowerCase(Locale.ROOT).replaceFirst("/+$", "");
    String whole = site.contains("://") ? site : "https://" + site;
    if (!SITE.matcher(whole).matches()) {
      throw new InvalidRequestException(
          "%s is not a website. Write it as https://www.example.com".formatted(written));
    }
    return whole;
  }

  private static String fingerprint(String text) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
