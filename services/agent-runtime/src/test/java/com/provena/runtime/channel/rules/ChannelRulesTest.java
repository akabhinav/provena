package com.provena.runtime.channel.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.platform.error.NotAllowedException;
import com.provena.runtime.channel.model.Channel;
import com.provena.runtime.channel.model.OutsideEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChannelRulesTest {

  private static final List<String> LIST = List.of("@example.com", "partner.org", "Lee@other.net");
  private static final Instant NOW = Instant.ofEpochSecond(1_800_000_000);

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "asha@example.com|true",
        "Asha Rao <ASHA@Example.com>|true",
        "bills@partner.org|true",
        "lee@other.net|true",
        "eve@notexample.com|false",
        "eve@evilpartner.org|false",
        "mallee@other.net|false",
        "eve@example.com.evil.net|false",
        "'asha@example.com, eve@evil.net'|false",
        "'\"asha@example.com\" <eve@evil.net>'|false",
        "nobody|false"
      })
  void onlyAWriterOnTheListIsLetIn(String from, boolean isAllowed) {
    boolean isLetIn =
        SenderRules.addressIn(from)
            .filter(address -> SenderRules.isAllowed(address, LIST))
            .isPresent();
    assertThat(isLetIn).isEqualTo(isAllowed);
  }

  @Test
  void aCopyOfAnEventWithAnotherIdIsRefused() {
    String time = String.valueOf(NOW.getEpochSecond());
    String signature = "sha256=" + SignatureRules.sign("secret", time + ".one.{}");

    assertThatCode(() -> check(new OutsideEvent("{}", time, signature, "one")))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> check(new OutsideEvent("{}", time, signature, "two")))
        .isInstanceOf(NotAllowedException.class);
    assertThatThrownBy(() -> check(new OutsideEvent("{}", time, signature, null)))
        .isInstanceOf(NotAllowedException.class);
  }

  @Test
  void anEventWithoutAnIdNeedsOnlyTimeAndBody() {
    String time = String.valueOf(NOW.getEpochSecond());
    String signature = "sha256=" + SignatureRules.sign("secret", time + ".{}");

    assertThatCode(() -> check(new OutsideEvent("{}", time, signature, null)))
        .doesNotThrowAnyException();
  }

  private static void check(OutsideEvent event) {
    SignatureRules.requireValid(Channel.Kind.WEBHOOK, "secret", event, NOW);
  }
}
