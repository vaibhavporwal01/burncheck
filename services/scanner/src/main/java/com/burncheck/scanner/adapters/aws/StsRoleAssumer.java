package com.burncheck.scanner.adapters.aws;

import com.burncheck.scanner.application.port.AccountReader;
import com.burncheck.scanner.application.port.AssumeRoleDeniedException;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.application.port.RoleAssumer;
import com.burncheck.scanner.domain.ScanTarget;
import java.util.Objects;
import java.util.function.BiFunction;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.Credentials;

/**
 * The only STS call in BurnCheck (CLAUDE.md security rule 2): one AssumeRole per scan into the
 * student's BurnCheckReadOnly role, with the link's ExternalId, for 15 minutes, session {@code
 * burncheck-<uid>}.
 *
 * <p>The credentials are used as they are and never refreshed. An auto-refreshing provider would
 * call AssumeRole again without reading the kill switch first. The scan budget (8 minutes) ends
 * well before the session does.
 */
public final class StsRoleAssumer implements RoleAssumer {

  /** SPEC "Sessions": 15-minute sessions. */
  static final int SESSION_SECONDS = 900;

  private final StsClient sts;
  private final BiFunction<AwsSessionCredentials, ScanTarget, AccountReader> readers;

  /**
   * @param readers builds the reader for one session; production passes {@code AwsAccountReader}
   */
  public StsRoleAssumer(
      StsClient sts, BiFunction<AwsSessionCredentials, ScanTarget, AccountReader> readers) {
    this.sts = Objects.requireNonNull(sts);
    this.readers = Objects.requireNonNull(readers);
  }

  @Override
  public AccountReader assume(ScanTarget target) {
    Credentials credentials;
    try {
      credentials =
          sts.assumeRole(r ->
                  r.roleArn(target.roleArn())
                      .roleSessionName(target.sessionName())
                      .externalId(target.externalId().reveal())
                      .durationSeconds(SESSION_SECONDS))
              .credentials();
    } catch (AwsServiceException e) {
      // Messages from STS name the role and account, so only the error code is kept.
      if (isDenied(e)) {
        throw new AssumeRoleDeniedException("AssumeRole denied (" + code(e) + ")", null);
      }
      throw new RetryableScanException("AssumeRole failed (" + code(e) + ")", null);
    } catch (SdkException e) {
      throw new RetryableScanException(
          "AssumeRole failed (" + e.getClass().getSimpleName() + ")", null);
    }
    return readers.apply(
        AwsSessionCredentials.create(
            credentials.accessKeyId(), credentials.secretAccessKey(), credentials.sessionToken()),
        target);
  }

  static boolean isDenied(AwsServiceException e) {
    if (e.isThrottlingException()) {
      return false;
    }
    String code = code(e);
    return e.statusCode() == 403
        || "AccessDenied".equals(code)
        || "AccessDeniedException".equals(code)
        || "InvalidClientTokenId".equals(code);
  }

  private static String code(AwsServiceException e) {
    return e.awsErrorDetails() == null ? "unknown" : e.awsErrorDetails().errorCode();
  }
}
