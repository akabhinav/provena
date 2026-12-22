package com.provena.runtime.notice.client;

import com.provena.platform.error.RemoteCallException;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.http.OutsideHttp;
import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Sends messages to Slack. */
@Component
public class SlackClient {

  private static final String POST_MESSAGE = "https://slack.com/api/chat.postMessage";

  private static final Duration LONGEST_CALL = Duration.ofSeconds(10);

  private final RestClient http;
  private final OutsideAddressCheck addressCheck;
  private final String postMessageAddress;

  public SlackClient(
      OutsideHttp outsideHttp,
      OutsideAddressCheck addressCheck,
      @Value("${provena.slack-url:" + POST_MESSAGE + "}") String postMessageAddress) {
    this.http = outsideHttp.client(LONGEST_CALL);
    this.addressCheck = addressCheck;
    this.postMessageAddress = postMessageAddress;
  }

  /** Uses an incoming webhook, the simplest way to post into one channel. */
  public void sendToWebhook(String address, String text) {
    addressCheck.requireOutside(URI.create(address));
    http.post().uri(address).body(Map.of("text", text)).retrieve().toBodilessEntity();
  }

  /** Answers in the thread where somebody spoke to the agent. */
  public void reply(String botToken, String channel, @Nullable String thread, String text) {
    Map<String, String> message = new HashMap<>(Map.of("channel", channel, "text", text));
    if (thread != null) {
      message.put("thread_ts", thread);
    }
    JsonNode answer =
        http.post()
            .uri(postMessageAddress)
            .header("Authorization", "Bearer " + botToken)
            .body(message)
            .retrieve()
            .body(JsonNode.class);
    // Slack answers 200 even when it refuses a message.
    if (answer == null || !answer.path("ok").asBoolean()) {
      String error = answer == null ? "no answer" : answer.path("error").asString("unknown");
      throw new RemoteCallException(
          HttpStatus.BAD_GATEWAY, "slack_refused", "Slack refused the message: " + error, 0);
    }
  }
}
