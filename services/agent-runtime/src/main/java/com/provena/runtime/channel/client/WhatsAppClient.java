package com.provena.runtime.channel.client;

import com.provena.platform.http.OutsideHttp;
import com.provena.runtime.channel.rules.WhatsAppRules;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Sends messages with the WhatsApp Cloud API of Meta. */
@Component
public class WhatsAppClient {

  private static final Logger log = LoggerFactory.getLogger(WhatsAppClient.class);
  private static final Duration LONGEST_CALL = Duration.ofSeconds(10);
  private static final String PRODUCT = "messaging_product";
  private static final String WHATSAPP = "whatsapp";

  private final RestClient http;
  private final String address;

  public WhatsAppClient(OutsideHttp outsideHttp, @Value("${provena.whatsapp-url}") String address) {
    this.http = outsideHttp.client(LONGEST_CALL);
    this.address = address;
  }

  /** The number of the company, and the token with which we may write in its name. */
  public record Sender(String account, String token) {}

  public void send(Sender sender, String address, String text) {
    // People without a phone number have an ID, and that goes into another field.
    String field = WhatsAppRules.isPhone(address) ? "to" : "recipient";
    Map<String, Object> message =
        Map.of(PRODUCT, WHATSAPP, field, address, "type", "text", "text", Map.of("body", text));
    post(sender, message);
  }

  /** Shows two blue ticks and "typing". Without them the talk still works, so a failure is fine. */
  public void showReading(Sender sender, String messageId) {
    Map<String, Object> sign =
        Map.of(
            PRODUCT,
            WHATSAPP,
            "status",
            "read",
            "message_id",
            messageId,
            "typing_indicator",
            Map.of("type", "text"));
    try {
      post(sender, sign);
    } catch (RestClientException failure) {
      log.info("WhatsApp did not show that we are reading: {}", failure.getMessage());
    }
  }

  private void post(Sender sender, Map<String, Object> body) {
    http.post()
        .uri(address + "/{account}/messages", sender.account())
        .header("Authorization", "Bearer " + sender.token())
        .body(body)
        .retrieve()
        .toBodilessEntity();
  }
}
