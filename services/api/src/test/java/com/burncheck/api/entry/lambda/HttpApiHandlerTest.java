package com.burncheck.api.entry.lambda;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amazonaws.services.lambda.runtime.ClientContext;
import com.amazonaws.services.lambda.runtime.CognitoIdentity;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Drives the real Lambda entry point with an HTTP API v2 event, so Spring boots for real. */
class HttpApiHandlerTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void unknownRouteIsA404ProblemResponse() throws IOException {
    JsonNode response = invoke("/v1/does-not-exist", "GET");

    assertEquals(404, response.get("statusCode").asInt());
    String contentType = header(response, "Content-Type");
    assertTrue(
        contentType.startsWith("application/problem+json"),
        () -> "expected problem+json but got " + contentType);
    assertEquals(404, JSON.readTree(response.get("body").asText()).get("status").asInt());
  }

  private static JsonNode invoke(String path, String method) throws IOException {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    new HttpApiHandler()
        .handleRequest(
            new ByteArrayInputStream(httpApiV2Event(path, method).getBytes(StandardCharsets.UTF_8)),
            output,
            new TestContext());
    return JSON.readTree(output.toByteArray());
  }

  /** The payload format 2.0 event API Gateway sends for an HTTP API route. */
  private static String httpApiV2Event(String path, String method) {
    return """
    {
      "version": "2.0",
      "routeKey": "ANY /v1/{proxy+}",
      "rawPath": "%1$s",
      "rawQueryString": "",
      "headers": {"accept": "application/json", "host": "api.example.test"},
      "requestContext": {
        "accountId": "111111111111",
        "apiId": "test",
        "domainName": "api.example.test",
        "http": {
          "method": "%2$s",
          "path": "%1$s",
          "protocol": "HTTP/1.1",
          "sourceIp": "203.0.113.1",
          "userAgent": "test"
        },
        "requestId": "test-request",
        "routeKey": "ANY /v1/{proxy+}",
        "stage": "$default",
        "time": "01/Jan/2026:00:00:00 +0000",
        "timeEpoch": 1767225600000
      },
      "isBase64Encoded": false
    }
    """
        .formatted(path, method);
  }

  private static final class TestContext implements Context {
    @Override
    public String getAwsRequestId() {
      return "test-request";
    }

    @Override
    public String getLogGroupName() {
      return "test";
    }

    @Override
    public String getLogStreamName() {
      return "test";
    }

    @Override
    public String getFunctionName() {
      return "test";
    }

    @Override
    public String getFunctionVersion() {
      return "1";
    }

    @Override
    public String getInvokedFunctionArn() {
      return "arn:aws:lambda:ap-south-1:111111111111:function:test";
    }

    @Override
    public CognitoIdentity getIdentity() {
      return null;
    }

    @Override
    public ClientContext getClientContext() {
      return null;
    }

    @Override
    public int getRemainingTimeInMillis() {
      return 30_000;
    }

    @Override
    public int getMemoryLimitInMB() {
      return 1024;
    }

    @Override
    public LambdaLogger getLogger() {
      return null;
    }
  }

  private static String header(JsonNode response, String name) {
    for (String field : new String[] {"headers", "multiValueHeaders"}) {
      JsonNode headers = response.get(field);
      if (headers == null) {
        continue;
      }
      for (var entry : headers.properties()) {
        if (entry.getKey().equalsIgnoreCase(name)) {
          JsonNode value = entry.getValue();
          return value.isArray() ? value.get(0).asText() : value.asText();
        }
      }
    }
    return "";
  }
}
