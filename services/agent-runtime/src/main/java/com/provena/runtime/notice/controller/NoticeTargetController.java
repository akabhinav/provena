package com.provena.runtime.notice.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.notice.model.NewNoticeTarget;
import com.provena.runtime.notice.model.NoticeTargetView;
import com.provena.runtime.notice.service.NoticeTargetService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets admins choose who is told about decisions, and how. */
@RestController
@RequestMapping("/v1/notice-targets")
public class NoticeTargetController {

  private final NoticeTargetService noticeTargetService;

  public NoticeTargetController(NoticeTargetService noticeTargetService) {
    this.noticeTargetService = noticeTargetService;
  }

  @GetMapping
  public List<NoticeTargetView> list(Caller caller) {
    return noticeTargetService.list(caller);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public void add(Caller caller, @Valid @RequestBody NewNoticeTarget request) {
    noticeTargetService.add(caller, request);
  }

  @DeleteMapping("/{targetId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(Caller caller, @PathVariable UUID targetId) {
    noticeTargetService.remove(caller, targetId);
  }
}
