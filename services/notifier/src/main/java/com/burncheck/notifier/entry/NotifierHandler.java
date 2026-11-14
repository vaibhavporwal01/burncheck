package com.burncheck.notifier.entry;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import java.util.Map;

/**
 * Lambda entry point for notifications. The report diff, FCM and SES arrive in prompt 12.
 *
 * <p>Until then it does no work and says so: every invocation returns {@code not_implemented}. The
 * event is neither read nor logged.
 */
public final class NotifierHandler
    implements RequestHandler<Map<String, Object>, Map<String, String>> {

  static final Map<String, String> NOT_IMPLEMENTED = Map.of("status", "not_implemented");

  @Override
  public Map<String, String> handleRequest(Map<String, Object> event, Context context) {
    return NOT_IMPLEMENTED;
  }
}
