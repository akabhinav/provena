package com.provena.studio.testing.controller;

import com.provena.studio.testing.model.Attack;
import com.provena.studio.testing.rules.SecurityCases;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Shows which attacks an agent can be tested with. */
@RestController
@RequestMapping("/v1/attacks")
public class AttackController {

  @GetMapping
  public List<Attack> list() {
    return SecurityCases.catalog();
  }
}
