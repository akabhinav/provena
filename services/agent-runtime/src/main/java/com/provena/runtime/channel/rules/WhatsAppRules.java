package com.provena.runtime.channel.rules;

import com.provena.platform.error.InvalidRequestException;
import com.provena.runtime.channel.model.WhatsAppMessage;
import com.provena.runtime.run.model.RunPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Reads messages from WhatsApp, and writes answers in the way that WhatsApp shows them. */
public final class WhatsAppRules {

  private static final int LONGEST_MESSAGE = 4_000;
  private static final int VISITOR_LETTERS = 32;
  private static final int LONGEST_NUMBER = 15;
  private static final Pattern PHONE = Pattern.compile("\\d{6," + LONGEST_NUMBER + "}");
  private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6}\\s+(.+?)\\s*#*$");
  private static final Pattern BOLD = Pattern.compile("\\*\\*(\\S(?:.*?\\S)?)\\*\\*");
  private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)");
  private static final Pattern BULLET = Pattern.compile("(?m)^(\\s*)\\*\\s+");

  private WhatsAppRules() {}

  /** One event can hold messages for several numbers of a company. Only those of one count here. */
  public static List<WhatsAppMessage> messagesIn(JsonNode event, String account) {
    return list(event.path("entry"))
        .flatMap(entry -> list(entry.path("changes")))
        .map(change -> change.path("value"))
        .filter(
            value -> account.equals(value.path("metadata").path("phone_number_id").asString("")))
        .flatMap(value -> list(value.path("messages")))
        .filter(message -> !senderOf(message).isEmpty())
        .map(WhatsAppRules::toMessage)
        .toList();
  }

  public static boolean isPhone(String address) {
    return PHONE.matcher(address).matches();
  }

  /** We store no phone number as the name of a person, only its fingerprint. */
  public static String visitorOf(UUID channelId, String personId) {
    return RunPlan.VISITOR
        + SignatureRules.sign("whatsapp:" + channelId, personId).substring(0, VISITOR_LETTERS);
  }

  /** The word that we agree on with Meta. It comes from the secret, so nobody else can know it. */
  public static String checkWord(UUID channelId, String appSecret) {
    return SignatureRules.sign(appSecret, "check:" + channelId).substring(0, VISITOR_LETTERS);
  }

  public static List<String> cleanPhones(List<String> written) {
    List<String> phones =
        written.stream().map(phone -> phone.replaceAll("[+()\\s.-]", "")).distinct().toList();
    phones.stream()
        .filter(phone -> !isPhone(phone))
        .findFirst()
        .ifPresent(wrong -> {
          throw new InvalidRequestException(
              "Write each phone number with its country, such as +919876543210");
        });
    return phones;
  }

  /** WhatsApp has its own marks: one star for bold, and no names for links. */
  public static List<String> partsOf(String answer) {
    String text = BULLET.matcher(answer).replaceAll("$1- ");
    text = BOLD.matcher(text).replaceAll("*$1*");
    text = HEADING.matcher(text).replaceAll(found -> "*" + plain(found.group(1)) + "*");
    text = LINK.matcher(text).replaceAll("$1: $2");
    return split(WebsiteRules.withoutSources(text).strip());
  }

  /** A star inside a heading would end the bold text too early. A dollar has a meaning here. */
  private static String plain(String heading) {
    return heading.replace("*", "").replace("\\", "\\\\").replace("$", "\\$");
  }

  /** Cuts a long answer between paragraphs, lines or words, whatever comes first. */
  private static List<String> split(String text) {
    List<String> parts = new ArrayList<>();
    String rest = text;
    while (rest.length() > LONGEST_MESSAGE) {
      int cut = cutOf(rest.substring(0, LONGEST_MESSAGE));
      parts.add(rest.substring(0, cut).strip());
      rest = rest.substring(cut).strip();
    }
    parts.add(rest);
    return parts;
  }

  private static int cutOf(String window) {
    return Stream.of("\n\n", "\n", " ")
        .map(window::lastIndexOf)
        .filter(place -> place > LONGEST_MESSAGE / 2)
        .findFirst()
        .orElse(LONGEST_MESSAGE);
  }

  private static WhatsAppMessage toMessage(JsonNode message) {
    String phone = message.path("from").asString("");
    String personId = message.path("from_user_id").asString(phone);
    return new WhatsAppMessage(
        message.path("id").asString(),
        personId,
        phone.isEmpty() ? personId : phone,
        textOf(message));
  }

  private static String senderOf(JsonNode message) {
    return message.path("from_user_id").asString(message.path("from").asString(""));
  }

  /** A person can also press a button or choose from a list. Both carry a text. */
  private static @Nullable String textOf(JsonNode message) {
    return Stream.of(
            "/text/body",
            "/button/text",
            "/interactive/button_reply/title",
            "/interactive/list_reply/title")
        .map(place -> message.at(place).asString(""))
        .filter(text -> !text.isBlank())
        .findFirst()
        .orElse(null);
  }

  private static Stream<JsonNode> list(JsonNode node) {
    return node.valueStream();
  }
}
