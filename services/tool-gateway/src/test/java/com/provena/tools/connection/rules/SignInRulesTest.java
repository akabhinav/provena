package com.provena.tools.connection.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.tools.connection.model.SignInPlace;
import com.provena.tools.connection.model.SignInReturn;
import org.junit.jupiter.api.Test;

class SignInRulesTest {

  private static final SignInPlace PLACE = place("https://login.example.com", true);

  @Test
  void thePageKnowsWhoWeAreAndNeverTheProof() {
    String page = SignInRules.pageOf(PLACE, "https://studio.test/tools/signed-in", "st", "proof");

    assertThat(page)
        .startsWith("https://login.example.com/start?prompt=consent&response_type=code")
        .contains("redirect_uri=https%3A%2F%2Fstudio.test%2Ftools%2Fsigned-in")
        .contains("scope=read%20write%26more")
        .contains("code_challenge_method=S256")
        .doesNotContain("proof");
  }

  @Test
  void anAnswerOfAnotherServerIsRefused() {
    assertThat(SignInRules.codeIn(answer("c", "https://login.example.com"), PLACE)).isEqualTo("c");
    assertThatThrownBy(() -> SignInRules.codeIn(answer("c", "https://evil.example"), PLACE))
        .hasMessageContaining("did not come from the app");
    assertThatThrownBy(() -> SignInRules.codeIn(answer("c", null), PLACE))
        .hasMessageContaining("did not come from the app");
    assertThat(SignInRules.codeIn(answer("c", null), place("https://login.example.com", false)))
        .isEqualTo("c");
  }

  @Test
  void whoSaysNoAtTheAppReadsThat() {
    SignInReturn no = new SignInReturn("st", null, "https://login.example.com", "access_denied");
    assertThatThrownBy(() -> SignInRules.codeIn(no, PLACE)).hasMessageContaining("You said no");
  }

  @Test
  void readsWhatAnAppDemands() {
    String header = "Bearer resource_metadata=\"https://a.test/x\", scope=\"files:read\"";
    assertThat(SignInRules.partOf(header, "resource_metadata")).contains("https://a.test/x");
    assertThat(SignInRules.partOf(header, "scope")).contains("files:read");
    assertThat(SignInRules.partOf(null, "scope")).isEmpty();
  }

  private static SignInReturn answer(String code, String iss) {
    return new SignInReturn("st", code, iss, null);
  }

  private static SignInPlace place(String issuer, boolean namesIssuer) {
    return new SignInPlace(
        "https://login.example.com/start?prompt=consent",
        "https://login.example.com/token",
        "us",
        "read write&more",
        "https://app.example.com/mcp",
        issuer,
        namesIssuer);
  }
}
