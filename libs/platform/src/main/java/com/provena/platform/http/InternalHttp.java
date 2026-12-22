package com.provena.platform.http;

import com.provena.platform.security.InternalTokens;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Builds clients for calls between Provena services. */
@Component
public class InternalHttp {

  private final RestClient.Builder builder;
  private final InternalTokens tokens;

  public InternalHttp(RestClient.Builder builder, InternalTokens tokens) {
    this.builder = builder;
    this.tokens = tokens;
  }

  public InternalClient to(String serviceName, String address, Duration timeout) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build());
    requests.setReadTimeout(timeout);
    RestClient http = builder.clone().baseUrl(address).requestFactory(requests).build();
    return new InternalClient(http, serviceName, tokens);
  }
}
