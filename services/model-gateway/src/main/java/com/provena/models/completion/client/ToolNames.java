package com.provena.models.completion.client;

import com.provena.contract.completion.ToolOffer;
import java.util.List;

/** Providers do not allow dots in tool names, so orders.get travels as orders__get. */
final class ToolNames {

  private ToolNames() {}

  static String toProvider(String name) {
    return name.replace(".", "__");
  }

  /** An unknown name is passed on as it is. The runtime then rejects it with a clear message. */
  static String fromProvider(String name, List<ToolOffer> tools) {
    return tools.stream()
        .map(ToolOffer::name)
        .filter(known -> toProvider(known).equals(name))
        .findFirst()
        .orElse(name);
  }
}
