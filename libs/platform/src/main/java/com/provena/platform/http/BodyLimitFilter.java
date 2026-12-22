package com.provena.platform.http;

import com.provena.platform.error.ErrorResponse;
import com.provena.spec.SpecJson;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Refuses very large requests before they fill the memory. It runs before the sign-in check. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BodyLimitFilter extends OncePerRequestFilter {

  private static final long LARGEST = 32L * 1024 * 1024;

  /** Strangers may send to this path, so it gets much less. Mail and events are small. */
  private static final String OPEN_PATH = "/v1/hooks/";

  private static final long LARGEST_FROM_STRANGERS = 1024L * 1024;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain next)
      throws ServletException, IOException {
    long limit = request.getRequestURI().startsWith(OPEN_PATH) ? LARGEST_FROM_STRANGERS : LARGEST;
    if (request.getContentLengthLong() > limit) {
      refuse(response);
      return;
    }
    // The sender may also name no length, so the bytes are counted while they arrive.
    next.doFilter(new LimitedRequest(request, limit), response);
  }

  private void refuse(HttpServletResponse response) throws IOException {
    response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response
        .getOutputStream()
        .write(
            SpecJson.MAPPER.writeValueAsBytes(
                new ErrorResponse("too_large", "This is too large", "")));
  }
}
