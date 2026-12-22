package com.provena.studio.marketplace.controller;

import com.provena.platform.security.Caller;
import com.provena.studio.agent.model.AgentView;
import com.provena.studio.marketplace.model.PackageView;
import com.provena.studio.marketplace.model.ReviewPackage;
import com.provena.studio.marketplace.model.SharePackage;
import com.provena.studio.marketplace.service.MarketplaceService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets companies share and install agents. */
@RestController
@RequestMapping("/v1/packages")
public class MarketplaceController {

  private final MarketplaceService marketplaceService;

  public MarketplaceController(MarketplaceService marketplaceService) {
    this.marketplaceService = marketplaceService;
  }

  @GetMapping
  public List<PackageView> list(Caller caller) {
    return marketplaceService.list(caller);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public PackageView share(Caller caller, @Valid @RequestBody SharePackage request) {
    return marketplaceService.share(caller, request);
  }

  @PostMapping("/{packageId}/install")
  @ResponseStatus(HttpStatus.CREATED)
  public AgentView install(Caller caller, @PathVariable UUID packageId) {
    return marketplaceService.install(caller, packageId);
  }

  @PutMapping("/{packageId}/review")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void review(
      Caller caller, @PathVariable UUID packageId, @Valid @RequestBody ReviewPackage decision) {
    marketplaceService.review(caller, packageId, decision);
  }
}
