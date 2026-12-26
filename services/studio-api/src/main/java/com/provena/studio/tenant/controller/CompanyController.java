package com.provena.studio.tenant.controller;

import com.provena.platform.security.Caller;
import com.provena.studio.tenant.model.CompanyRules;
import com.provena.studio.tenant.model.Me;
import com.provena.studio.tenant.model.Person;
import com.provena.studio.tenant.model.RenameCompany;
import com.provena.studio.tenant.model.SaveRules;
import com.provena.studio.tenant.service.CompanyRulesService;
import com.provena.studio.tenant.service.CompanyService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Shows who is signed in, and lets an admin name the company. */
@RestController
@RequestMapping("/v1")
public class CompanyController {

  private final CompanyService companyService;
  private final CompanyRulesService companyRulesService;

  public CompanyController(CompanyService companyService, CompanyRulesService companyRulesService) {
    this.companyService = companyService;
    this.companyRulesService = companyRulesService;
  }

  @GetMapping("/me")
  public Me read(Caller caller) {
    return companyService.read(caller);
  }

  /** Names for the user IDs that other services keep. */
  @GetMapping("/people")
  public List<Person> readPeople(Caller caller) {
    return companyService.readPeople(caller);
  }

  @PutMapping("/company")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void rename(Caller caller, @Valid @RequestBody RenameCompany request) {
    companyService.rename(caller, request.name());
  }

  @GetMapping("/company/rules")
  public CompanyRules readRules(Caller caller) {
    return companyRulesService.read(caller);
  }

  @PutMapping("/company/rules")
  public CompanyRules saveRules(Caller caller, @Valid @RequestBody SaveRules request) {
    return companyRulesService.save(caller, request.text());
  }
}
