package com.provena.platform.http;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.platform.error.InvalidRequestException;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OutsideAddressCheckTest {

  private final OutsideAddressCheck check = new OutsideAddressCheck(List.of("test-app"));

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://127.0.0.1/x",
        "https://169.254.169.254/latest/meta-data",
        "https://10.0.0.8",
        "https://[::1]/",
        "https://[fd00::1]/",
        "https://0.1.2.3",
        "https://100.64.0.1",
        "https://192.0.0.8",
        "https://198.19.255.1",
        "https://250.1.2.3",
        "https://[::ffff:10.0.0.8]/",
        "https://[64:ff9b::a9fe:a9fe]/",
        "https://[2002:7f00:1::]/",
        "http://8.8.8.8",
        "file:///etc/passwd"
      })
  void aPrivateOrUnsafeAddressIsRefused(String address) {
    assertThatThrownBy(() -> check.requireOutside(URI.create(address)))
        .isInstanceOf(InvalidRequestException.class);
  }

  @Test
  void aPublicAddressAndATrustedHostAreAllowed() {
    check.requireOutside(URI.create("https://8.8.8.8/api"));
    check.requireOutside(URI.create("https://[2606:4700:4700::1111]/"));
    check.requireOutside(URI.create("https://198.17.0.1"));
    check.requireOutside(URI.create("http://test-app:9000"));
  }
}
