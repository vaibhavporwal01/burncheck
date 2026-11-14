package com.burncheck.api.entry.lambda;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2WebSocketEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WebSocketHandlerTest {

  private final WebSocketHandler handler = new WebSocketHandler();

  @ParameterizedTest
  @CsvSource({"$connect,401", "$default,401", "anything-else,401", "$disconnect,200"})
  void refusesEverythingExceptDisconnect(String routeKey, int expectedStatus) {
    APIGatewayV2WebSocketEvent.RequestContext requestContext =
        new APIGatewayV2WebSocketEvent.RequestContext();
    requestContext.setRouteKey(routeKey);
    APIGatewayV2WebSocketEvent event = new APIGatewayV2WebSocketEvent();
    event.setRequestContext(requestContext);

    assertEquals(expectedStatus, handler.handleRequest(event, null).getStatusCode());
  }

  @Test
  void refusesAnEventWithNoRequestContext() {
    assertEquals(
        401, handler.handleRequest(new APIGatewayV2WebSocketEvent(), null).getStatusCode());
    assertEquals(401, handler.handleRequest(null, null).getStatusCode());
  }
}
