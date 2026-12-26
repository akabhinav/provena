package com.provena.studio.tenant.controller;

import com.provena.platform.security.Caller;
import com.provena.studio.tenant.model.ChangePerson;
import com.provena.studio.tenant.model.Colleague;
import com.provena.studio.tenant.model.InvitePerson;
import com.provena.studio.tenant.model.PeopleView;
import com.provena.studio.tenant.service.PeopleService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets admins manage the people of their company. */
@RestController
@RequestMapping("/v1/company/people")
public class PeopleController {

  private final PeopleService peopleService;

  public PeopleController(PeopleService peopleService) {
    this.peopleService = peopleService;
  }

  @GetMapping
  public PeopleView read(Caller caller) {
    return peopleService.read(caller);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Colleague invite(Caller caller, @Valid @RequestBody InvitePerson request) {
    return peopleService.invite(caller, request);
  }

  @PostMapping("/{userId}/invitation")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void inviteAgain(Caller caller, @PathVariable UUID userId) {
    peopleService.inviteAgain(caller, userId);
  }

  @DeleteMapping("/{userId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(Caller caller, @PathVariable UUID userId) {
    peopleService.delete(caller, userId);
  }

  @PutMapping("/{userId}")
  public Colleague change(
      Caller caller, @PathVariable UUID userId, @Valid @RequestBody ChangePerson request) {
    return peopleService.change(caller, userId, request);
  }
}
