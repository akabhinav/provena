package com.provena.runtime.review.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.review.model.Opinion;
import com.provena.runtime.review.model.ReviewBoard;
import com.provena.runtime.review.model.RunOpinions;
import com.provena.runtime.review.service.OpinionService;
import com.provena.runtime.review.service.ReviewBoardService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What people think of the work of agents. */
@RestController
@RequestMapping("/v1")
public class ReviewController {

  private final OpinionService opinionService;
  private final ReviewBoardService reviewBoardService;

  public ReviewController(OpinionService opinionService, ReviewBoardService reviewBoardService) {
    this.opinionService = opinionService;
    this.reviewBoardService = reviewBoardService;
  }

  @GetMapping("/runs/{runId}/opinions")
  public RunOpinions opinions(Caller caller, @PathVariable UUID runId) {
    return opinionService.read(caller, runId);
  }

  @PutMapping("/runs/{runId}/thumb")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void giveThumb(
      Caller caller, @PathVariable UUID runId, @Valid @RequestBody Opinion opinion) {
    opinionService.giveThumb(caller, runId, opinion);
  }

  @PutMapping("/runs/{runId}/review")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void review(Caller caller, @PathVariable UUID runId, @Valid @RequestBody Opinion opinion) {
    opinionService.review(caller, runId, opinion);
  }

  @GetMapping("/agents/{agentId}/reviews")
  public ReviewBoard board(Caller caller, @PathVariable UUID agentId) {
    return reviewBoardService.read(caller, agentId);
  }
}
