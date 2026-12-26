package com.provena.runtime.channel.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.platform.error.InvalidRequestException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebsiteRulesTest {

  private static final UUID CHANNEL = UUID.randomUUID();

  @Test
  void aSiteMayBeWrittenInAnyUsualWay() {
    assertThat(
            WebsiteRules.cleanSites(
                List.of("www.Example.com/", "https://www.example.com", "http://localhost:4000")))
        .containsExactly("https://www.example.com", "http://localhost:4000");
  }

  @ParameterizedTest
  @ValueSource(strings = {"*", "https://a.com; script-src *", "https://a.com/shop", "javascript:x"})
  void nothingElseGetsIntoTheRulesOfTheBrowser(String site) {
    assertThatThrownBy(() -> WebsiteRules.cleanSites(List.of(site)))
        .isInstanceOf(InvalidRequestException.class);
  }

  @Test
  void aVisitorIsKnownOnlyByTheKeyAndOnlyInOneChannel() {
    String key = "a".repeat(64);
    String visitor = WebsiteRules.visitorOf(CHANNEL, key);

    assertThat(visitor).isEqualTo(WebsiteRules.visitorOf(CHANNEL, key)).doesNotContain(key);
    assertThat(visitor).isNotEqualTo(WebsiteRules.visitorOf(UUID.randomUUID(), key));
    assertThatThrownBy(() -> WebsiteRules.visitorOf(CHANNEL, "short"))
        .isInstanceOf(InvalidRequestException.class);
  }

  @Test
  void visitorsDoNotSeeTheMarksOfOurDocuments() {
    assertThat(WebsiteRules.withoutSources("You get 24 days. [source: 97af39ab-1] Enjoy [them]!"))
        .isEqualTo("You get 24 days. Enjoy [them]!");
  }
}
