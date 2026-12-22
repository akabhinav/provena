package com.provena.platform.audit.controller;

import com.provena.platform.audit.AuditEvent;
import com.provena.platform.audit.service.ReadAuditService;
import com.provena.platform.security.Caller;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Lets admins read this service's part of the audit log. */
@RestController
@RequestMapping("/v1/audit")
public class AuditController {

  private final ReadAuditService readAuditService;

  public AuditController(ReadAuditService readAuditService) {
    this.readAuditService = readAuditService;
  }

  @GetMapping
  public List<AuditEvent> list(
      Caller caller, @RequestParam LocalDate from, @RequestParam LocalDate to) {
    return readAuditService.read(caller, from, to);
  }
}
