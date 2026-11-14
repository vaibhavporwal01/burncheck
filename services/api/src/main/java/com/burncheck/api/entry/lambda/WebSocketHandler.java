package com.burncheck.api.entry.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2WebSocketEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2WebSocketResponse;

/**
 * Lambda entry point for the API Gateway WebSocket API (scan progress).
 *
 * <p>Fails closed: there is no connection auth until prompt 12, so every connection attempt is
 * refused with 401 and no message is accepted.
 */
public final class WebSocketHandler
    implements RequestHandler<APIGatewayV2WebSocketEvent, APIGatewayV2WebSocketResponse> {

  private static final String DISCONNECT = "$disconnect";

  @Override
  public APIGatewayV2WebSocketResponse handleRequest(
      APIGatewayV2WebSocketEvent event, Context context) {
    String routeKey =
        event == null || event.getRequestContext() == null
            ? null
            : event.getRequestContext().getRouteKey();
    // A disconnect is only a notification; there is nothing to refuse.
    return response(DISCONNECT.equals(routeKey) ? 200 : 401);
  }

  private static APIGatewayV2WebSocketResponse response(int status) {
    APIGatewayV2WebSocketResponse response = new APIGatewayV2WebSocketResponse();
    response.setStatusCode(status);
    return response;
  }
}
