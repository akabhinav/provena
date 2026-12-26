package com.provena.models.completion.controller;

import com.provena.contract.completion.AnswerPiece;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.service.ModelCallService;
import com.provena.platform.error.PlatformException;
import com.provena.platform.security.Caller;
import com.provena.spec.SpecJson;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Passes an answer on while it is written: one piece in each line, and the whole one at the end.
 */
@RestController
@RequestMapping("/internal/completions/stream")
public class ModelStreamController {

  private final ModelCallService modelCallService;

  public ModelStreamController(ModelCallService modelCallService) {
    this.modelCallService = modelCallService;
  }

  @PostMapping
  public void complete(
      Caller caller, @Valid @RequestBody CompletionRequest request, HttpServletResponse line)
      throws IOException {
    Listener listener = new Listener(line);
    CompletionResponse whole;
    try {
      whole = modelCallService.complete(caller.tenantId(), request, listener);
    } catch (PlatformException error) {
      if (!line.isCommitted()) {
        throw error;
      }
      // The status is already on its way, so the last line says what went wrong.
      listener.write(
          AnswerPiece.failed(
              error.status().value(), error.code(), String.valueOf(error.getMessage())));
      return;
    }
    listener.write(AnswerPiece.last(whole));
  }

  private record Listener(HttpServletResponse line) implements AnswerListener {

    @Override
    public void onText(String piece) {
      write(AnswerPiece.of(piece));
    }

    @Override
    public void onStartAgain() {
      write(AnswerPiece.again());
    }

    void write(AnswerPiece piece) {
      try {
        line.setContentType("application/x-ndjson");
        line.getOutputStream()
            .write((SpecJson.write(piece) + "\n").getBytes(StandardCharsets.UTF_8));
        line.flushBuffer();
      } catch (IOException closed) {
        throw new UncheckedIOException(closed);
      }
    }
  }
}
