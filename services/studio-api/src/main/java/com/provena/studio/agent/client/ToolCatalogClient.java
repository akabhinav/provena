package com.provena.studio.agent.client;

import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import com.provena.spec.ToolDescription;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Reads which tools a company has. */
@Component
public class ToolCatalogClient {

  private final InternalClient gateway;

  public ToolCatalogClient(
      InternalHttp http, @Value("${provena.tool-gateway-url}") String address) {
    this.gateway = http.to("tool-gateway", address, Duration.ofSeconds(10));
  }

  public List<ToolDescription> tools(Caller caller) {
    return List.of(gateway.get(caller, "/internal/tools", ToolDescription[].class));
  }
}
