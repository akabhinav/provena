package com.provena.platform.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class BodyLimitFilterTest {

  private static final int TWO_MEGABYTES = 2 * 1024 * 1024;

  private final BodyLimitFilter filter = new BodyLimitFilter();

  @Test
  void aStrangerCannotSendALargeBody() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain next = new MockFilterChain();

    filter.doFilter(request("/v1/hooks/1", TWO_MEGABYTES), response, next);

    assertThat(response.getStatus()).isEqualTo(413);
    assertThat(next.getRequest()).isNull();
  }

  @Test
  void aBodyWithoutALengthBreaksOffAtTheLimit() throws Exception {
    MockFilterChain next = new MockFilterChain();
    MockHttpServletRequest silent =
        new MockHttpServletRequest("POST", "/v1/hooks/1") {
          @Override
          public long getContentLengthLong() {
            return -1;
          }
        };
    silent.setContent(new byte[TWO_MEGABYTES]);

    filter.doFilter(silent, new MockHttpServletResponse(), next);

    assertThatThrownBy(() -> next.getRequest().getInputStream().readAllBytes())
        .isInstanceOf(IOException.class);
  }

  @Test
  void aNormalBodyArrivesWhole() throws Exception {
    MockFilterChain next = new MockFilterChain();

    filter.doFilter(request("/internal/page", TWO_MEGABYTES), new MockHttpServletResponse(), next);

    assertThat(next.getRequest().getInputStream().readAllBytes()).hasSize(TWO_MEGABYTES);
  }

  private static MockHttpServletRequest request(String path, int size) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
    request.setContent(new byte[size]);
    return request;
  }
}
