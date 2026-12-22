package com.provena.platform.error;

import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** The one place that turns errors into HTTP answers. */
@RestControllerAdvice
public class ErrorHandler {

  private static final Logger log = LoggerFactory.getLogger(ErrorHandler.class);

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(PlatformException error) {
    ResponseEntity.BodyBuilder answer = ResponseEntity.status(error.status());
    if (error instanceof TryAgainLaterException later) {
      answer.header(HttpHeaders.RETRY_AFTER, String.valueOf(later.afterSeconds()));
    }
    if (error instanceof RemoteCallException remote && remote.afterSeconds() > 0) {
      answer.header(HttpHeaders.RETRY_AFTER, String.valueOf(remote.afterSeconds()));
    }
    return answer.body(new ErrorResponse(error.code(), error.getMessage(), newTraceId()));
  }

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(MethodArgumentNotValidException error) {
    String message =
        error.getFieldErrors().stream()
            .map(field -> field.getField() + " " + field.getDefaultMessage())
            .collect(Collectors.joining(". "));
    return badRequest(message);
  }

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(MissingRequestHeaderException error) {
    return badRequest("The header " + error.getHeaderName() + " is missing");
  }

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(HttpMessageNotReadableException error) {
    return badRequest("The request body is not valid JSON, or a value has the wrong type");
  }

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(MethodArgumentTypeMismatchException error) {
    return badRequest(error.getName() + " has the wrong format");
  }

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(NoResourceFoundException error) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ErrorResponse("not_found", "This address does not exist", newTraceId()));
  }

  /** The caller went away before the answer was written, so there is nobody to answer. */
  @ExceptionHandler
  void handle(AsyncRequestNotUsableException error) {
    log.debug("The caller closed the connection");
  }

  @ExceptionHandler
  ResponseEntity<ErrorResponse> handle(Exception error) {
    String traceId = newTraceId();
    log.error("Unexpected error {}", traceId, error);
    String message = "Sorry, something went wrong on our side. Quote " + traceId + " to support.";
    return ResponseEntity.internalServerError()
        .body(new ErrorResponse("unexpected", message, traceId));
  }

  private ResponseEntity<ErrorResponse> badRequest(String message) {
    return ResponseEntity.badRequest()
        .body(new ErrorResponse("invalid_request", message, newTraceId()));
  }

  private String newTraceId() {
    return UUID.randomUUID().toString().substring(0, 8);
  }
}
