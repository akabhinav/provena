package com.provena.studio.agent.client;

import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Reads which collections of documents a company has. */
@Component
public class KnowledgeCatalogClient {

  private final InternalClient knowledge;

  public KnowledgeCatalogClient(
      InternalHttp http, @Value("${provena.knowledge-url}") String address) {
    this.knowledge = http.to("knowledge", address, Duration.ofSeconds(10));
  }

  public Set<String> collections(Caller caller) {
    return Set.of(knowledge.get(caller, "/internal/collections", String[].class));
  }
}
