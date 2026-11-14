package com.burncheck.ai.entry;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import java.util.Map;

/**
 * Lambda entry point for the AI service. Spring AI, the providers and the tools arrive in prompt
 * 13.
 *
 * <p>Until then it does no work and says so: every invocation returns {@code not_implemented}. The
 * event is neither read nor logged.
 */
public final class AiHandler implements RequestHandler<Map<String, Object>, Map<String, String>> {

  static final Map<String, String> NOT_IMPLEMENTED = Map.of("status", "not_implemented");

  @Override
  public Map<String, String> handleRequest(Map<String, Object> event, Context context) {
    return NOT_IMPLEMENTED;
  }
}
