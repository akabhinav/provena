package com.provena.runtime.privacy.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.privacy.model.ErasePerson;
import com.provena.runtime.privacy.model.Erasure;
import com.provena.runtime.privacy.model.Keeping;
import com.provena.runtime.privacy.service.PrivacyService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** How long runs are kept, and whose data is erased. */
@RestController
@RequestMapping("/v1/privacy")
public class PrivacyController {

  private final PrivacyService privacyService;

  public PrivacyController(PrivacyService privacyService) {
    this.privacyService = privacyService;
  }

  @GetMapping("/keeping")
  public Keeping readKeeping(Caller caller) {
    return privacyService.readKeeping(caller);
  }

  @PutMapping("/keeping")
  public Keeping saveKeeping(Caller caller, @Valid @RequestBody Keeping request) {
    return privacyService.saveKeeping(caller, request);
  }

  @GetMapping("/erasures")
  public List<Erasure> readErasures(Caller caller) {
    return privacyService.readErasures(caller);
  }

  @PostMapping("/erasures")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public void erase(Caller caller, @Valid @RequestBody ErasePerson request) {
    privacyService.erase(caller, request.userId());
  }
}
