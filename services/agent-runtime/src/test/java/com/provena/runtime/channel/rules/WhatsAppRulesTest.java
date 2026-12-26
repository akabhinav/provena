package com.provena.runtime.channel.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.platform.error.InvalidRequestException;
import com.provena.runtime.channel.model.WhatsAppMessage;
import com.provena.spec.SpecJson;
import java.util.List;
import org.junit.jupiter.api.Test;

class WhatsAppRulesTest {

  private static final String EVENT =
      """
      {"entry":[{"changes":[
        {"value":{"metadata":{"phone_number_id":"111111"},"messages":[
          {"from":"919876543210","from_user_id":"IN.1","id":"a","type":"text","text":{"body":"Hi"}},
          {"from_user_id":"IN.2","id":"b","type":"button","button":{"text":"Yes"}},
          {"from":"919876543211","id":"c","type":"image","image":{"id":"9"}}]}},
        {"value":{"metadata":{"phone_number_id":"222222"},"messages":[
          {"from":"919876543210","id":"d","type":"text","text":{"body":"For another number"}}]}},
        {"value":{"metadata":{"phone_number_id":"111111"},"statuses":[{"status":"read"}]}}]}]}
      """;

  @Test
  void onlyMessagesForTheOwnNumberAreRead() {
    assertThat(WhatsAppRules.messagesIn(SpecJson.MAPPER.readTree(EVENT), "111111"))
        .containsExactly(
            new WhatsAppMessage("a", "IN.1", "919876543210", "Hi"),
            new WhatsAppMessage("b", "IN.2", "IN.2", "Yes"),
            new WhatsAppMessage("c", "919876543211", "919876543211", null));
  }

  @Test
  void anAnswerLooksRightInWhatsApp() {
    String answer =
        """
        ## Leave for $5
        You have **12 days** [source: policy.pdf, page 2].
        * See [the policy](https://example.com/policy)\
        """;

    assertThat(WhatsAppRules.partsOf(answer))
        .containsExactly(
            """
            *Leave for $5*
            You have *12 days*.
            - See the policy: https://example.com/policy\
            """);
  }

  @Test
  void aLongAnswerIsCutBetweenWordsAndLosesNothing() {
    String answer = "word ".repeat(2_000).strip();

    List<String> parts = WhatsAppRules.partsOf(answer);

    assertThat(parts).hasSize(3).allMatch(part -> part.length() <= 4_000);
    assertThat(String.join(" ", parts)).isEqualTo(answer);
  }

  @Test
  void phonesAreWrittenInOneWay() {
    assertThat(WhatsAppRules.cleanPhones(List.of("+91 98765-43210", "919876543210")))
        .containsExactly("919876543210");
    assertThatThrownBy(() -> WhatsAppRules.cleanPhones(List.of("call me")))
        .isInstanceOf(InvalidRequestException.class);
  }
}
