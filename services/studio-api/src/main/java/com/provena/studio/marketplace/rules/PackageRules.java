package com.provena.studio.marketplace.rules;

import com.provena.spec.Autonomy;
import com.provena.spec.SpecJson;
import com.provena.spec.ToolDescription;
import com.provena.spec.ToolGrant;
import com.provena.studio.marketplace.model.PackageContent;
import com.provena.studio.marketplace.model.PackageView;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Decides what goes into a package and how careful an installed agent starts. */
public final class PackageRules {

  private PackageRules() {}

  /** An installed agent starts careful: it asks a person first, whatever its maker allowed it. */
  public static JsonNode firstDraft(PackageContent content) {
    ObjectNode draft = (ObjectNode) SpecJson.MAPPER.readTree(SpecJson.write(content.spec()));
    draft.set("rollout", SpecJson.MAPPER.valueToTree(Map.of("start_in", "suggest")));
    List<ToolDescription> tools = content.tools();
    draft
        .path("tools")
        .forEach(grant -> {
          boolean isWrite =
              tools.stream()
                  .anyMatch(
                      tool -> tool.isWrite() && tool.name().equals(grant.path("name").asString()));
          if (isWrite) {
            ((ObjectNode) grant).put("autonomy", "ask_first");
          }
        });
    return draft;
  }

  public static List<PackageView.Permission> permissions(PackageContent content) {
    return content.tools().stream()
        .map(tool ->
            new PackageView.Permission(
                tool.name(),
                tool.risk(),
                tool.description(),
                content
                    .spec()
                    .grantFor(tool.name())
                    .map(ToolGrant::autonomy)
                    .orElse(Autonomy.SUGGEST)))
        .toList();
  }
}
