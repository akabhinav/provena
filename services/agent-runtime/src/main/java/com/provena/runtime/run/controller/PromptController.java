package com.provena.runtime.run.controller;

import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.runtime.run.model.PromptQuestion;
import com.provena.runtime.run.model.PromptView;
import com.provena.runtime.run.service.ShowPromptService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets builders read the prompt that their agent gets. */
@RestController
@RequestMapping("/v1")
public class PromptController {

  private final ShowPromptService showPromptService;

  public PromptController(ShowPromptService showPromptService) {
    this.showPromptService = showPromptService;
  }

  @PostMapping("/prompt")
  public PromptView show(Caller caller, @Valid @RequestBody PromptQuestion question) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    return showPromptService.show(question);
  }
}
