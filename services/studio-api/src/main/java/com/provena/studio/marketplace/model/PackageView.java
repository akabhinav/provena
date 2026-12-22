package com.provena.studio.marketplace.model;

import com.provena.spec.Autonomy;
import com.provena.spec.ToolRisk;
import java.util.List;
import java.util.UUID;

/** A package as a shopper sees it, with every right that it asks for. */
public record PackageView(
    UUID packageId,
    String publisherName,
    String name,
    int version,
    String summary,
    AgentPackage.Status status,
    int installs,
    List<Permission> permissions,
    boolean isOwn) {

  /** One thing that the agent would be able to do. */
  public record Permission(String tool, ToolRisk risk, String description, Autonomy autonomy) {}
}
