package com.provena.models.completion.controller;

import com.provena.models.completion.model.NewOwnKey;
import com.provena.models.completion.model.OwnKeyOffer;
import com.provena.models.completion.service.OwnKeyService;
import com.provena.platform.security.Caller;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Shows and changes the company's own keys for model providers. For admins. */
@RestController
@RequestMapping("/v1/own-keys")
public class OwnKeyController {

  private final OwnKeyService ownKeyService;

  public OwnKeyController(OwnKeyService ownKeyService) {
    this.ownKeyService = ownKeyService;
  }

  @GetMapping
  public List<OwnKeyOffer> offers(Caller caller) {
    return ownKeyService.offers(caller);
  }

  @PutMapping("/{provider}")
  public List<OwnKeyOffer> save(
      Caller caller, @PathVariable String provider, @Valid @RequestBody NewOwnKey key) {
    ownKeyService.save(caller, provider, key);
    return ownKeyService.offers(caller);
  }

  @DeleteMapping("/{provider}")
  public List<OwnKeyOffer> remove(Caller caller, @PathVariable String provider) {
    ownKeyService.remove(caller, provider);
    return ownKeyService.offers(caller);
  }
}
