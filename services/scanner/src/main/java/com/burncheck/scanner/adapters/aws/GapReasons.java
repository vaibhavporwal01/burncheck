package com.burncheck.scanner.adapters.aws;

import com.burncheck.scanner.domain.CoverageGap.Reason;
import java.util.Set;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;

/** Maps an SDK failure to the coverage-gap reason shown in the report. */
public final class GapReasons {

  private static final Set<String> DENIED =
      Set.of(
          "AccessDenied",
          "AccessDeniedException",
          "UnauthorizedOperation",
          "UnauthorizedAccess",
          "AuthFailure",
          "OptInRequired");

  private GapReasons() {}

  public static Reason of(Throwable failure) {
    if (failure instanceof ApiCallTimeoutException
        || failure instanceof ApiCallAttemptTimeoutException) {
      return Reason.TIMEOUT;
    }
    if (failure instanceof AwsServiceException service) {
      if (service.isThrottlingException()) {
        return Reason.THROTTLED;
      }
      String code = service.awsErrorDetails() == null ? "" : service.awsErrorDetails().errorCode();
      if (service.statusCode() == 403 || DENIED.contains(code)) {
        return Reason.ACCESS_DENIED;
      }
    }
    return Reason.ERROR;
  }
}
