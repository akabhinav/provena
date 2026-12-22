package com.provena.platform.http;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Builds clients for addresses that customers choose. */
@Component
public class OutsideHttp {

  private static final Duration LONGEST_CONNECT = Duration.ofSeconds(5);

  private final RestClient.Builder builder;

  public OutsideHttp(RestClient.Builder builder) {
    this.builder = builder;
  }

  /** Redirects are not followed: a redirect could lead into a private network. */
  public RestClient client(Duration timeout) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(LONGEST_CONNECT)
                .build());
    requests.setReadTimeout(timeout);
    return builder.clone().requestFactory(requests).build();
  }
}
