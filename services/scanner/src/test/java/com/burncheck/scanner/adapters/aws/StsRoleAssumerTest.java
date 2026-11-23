package com.burncheck.scanner.adapters.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.scanner.application.port.AccountReader;
import com.burncheck.scanner.application.port.AssumeRoleDeniedException;
import com.burncheck.scanner.application.port.RetryableScanException;
import com.burncheck.scanner.domain.ExternalId;
import com.burncheck.scanner.domain.ScanTarget;
import com.burncheck.scanner.domain.inventory.Inventory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
import software.amazon.awssdk.services.sts.model.Credentials;

class StsRoleAssumerTest {

  private static final String SECRET = "test-external-id-0123456789abcdefABCDEF";
  private static final ScanTarget TARGET =
      new ScanTarget(
          "uid1",
          "link1",
          "111122223333",
          "arn:aws:iam::111122223333:role/BurnCheckReadOnly-dev-test-student",
          ExternalId.of(SECRET));

  private final List<AssumeRoleRequest> requests = new ArrayList<>();
  private RuntimeException failure;

  private final StsClient sts =
      new StsClient() {
        @Override
        public AssumeRoleResponse assumeRole(AssumeRoleRequest request) {
          requests.add(request);
          if (failure != null) {
            throw failure;
          }
          return AssumeRoleResponse.builder()
              .credentials(
                  Credentials.builder()
                      .accessKeyId("ASIA")
                      .secretAccessKey("secret")
                      .sessionToken("token")
                      .expiration(Instant.parse("2026-11-23T10:15:00Z"))
                      .build())
              .build();
        }

        @Override
        public String serviceName() {
          return "sts";
        }

        @Override
        public void close() {}
      };

  private final AccountReader reader =
      new AccountReader() {
        @Override
        public Inventory read(Instant deadline) {
          return null;
        }

        @Override
        public void close() {}
      };

  private AwsSessionCredentials received;

  private final StsRoleAssumer assumer =
      new StsRoleAssumer(
          sts,
          (credentials, target) -> {
            received = credentials;
            return reader;
          });

  @Test
  void assumesTheLinkRoleWithItsExternalIdForFifteenMinutes() {
    assertSame(reader, assumer.assume(TARGET));

    AssumeRoleRequest request = requests.get(0);
    assertEquals(TARGET.roleArn(), request.roleArn());
    assertEquals(SECRET, request.externalId());
    assertEquals(900, request.durationSeconds());
    assertEquals("burncheck-uid1", request.roleSessionName());
    assertEquals("ASIA", received.accessKeyId());
    assertEquals("token", received.sessionToken());
  }

  @Test
  void accessDeniedIsFinalAndItsMessageNamesNoArnOrAccount() {
    failure = StubClients.error(403, "AccessDenied");
    AssumeRoleDeniedException e =
        assertThrows(AssumeRoleDeniedException.class, () -> assumer.assume(TARGET));
    assertFalse(e.getMessage().contains("111122223333"), e.getMessage());
    assertFalse(e.getMessage().contains("arn:"), e.getMessage());
  }

  @Test
  void throttlingAndNetworkErrorsAreRetryable() {
    failure = StubClients.error(400, "Throttling");
    assertThrows(RetryableScanException.class, () -> assumer.assume(TARGET));

    failure = StubClients.error(500, "InternalFailure");
    assertThrows(RetryableScanException.class, () -> assumer.assume(TARGET));

    failure = SdkClientException.create("connection reset");
    assertThrows(RetryableScanException.class, () -> assumer.assume(TARGET));
  }
}
