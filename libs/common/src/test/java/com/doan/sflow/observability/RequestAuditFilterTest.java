package com.doan.sflow.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestAuditFilterTest {
  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void logsTraceableHttpMetadataWithoutQueryOrBodies() throws Exception {
    Logger logger = (Logger) LoggerFactory.getLogger(RequestAuditFilter.class);
    ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    MDC.clear();
    try {
      MockHttpServletRequest request =
          new MockHttpServletRequest("GET", "/api/t/acme/users");
      request.setQueryString("token=do-not-log");
      request.setAttribute("sflow.requestId", "trace-123");
      request.setAttribute("sflow.tenant", "acme");
      MockHttpServletResponse response = new MockHttpServletResponse();

      new RequestAuditFilter("org-service")
          .doFilter(
              request,
              response,
              (servletRequest, servletResponse) -> {
                response.setContentType("application/json");
                response.getWriter().write("{\"secret\":\"response-body\"}");
              });

      String message = appender.list.getFirst().getFormattedMessage();
      JsonNode event = objectMapper.readTree(message);
      assertEquals("http_request", event.get("event").asText());
      assertEquals("trace-123", event.get("trace.id").asText());
      assertEquals("trace-123", event.get("requestId").asText());
      assertEquals("/api/t/acme/users", event.get("path").asText());
      assertEquals(200, event.get("status").asInt());
      assertFalse(message.contains("do-not-log"));
      assertFalse(message.contains("response-body"));
    } finally {
      logger.detachAppender(appender);
      appender.stop();
      MDC.clear();
    }
  }
}
