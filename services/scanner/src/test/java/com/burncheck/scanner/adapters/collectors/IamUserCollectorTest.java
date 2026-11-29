package com.burncheck.scanner.adapters.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.adapters.aws.StubClients;
import com.burncheck.scanner.domain.inventory.IamUser;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.iam.IamClient;
import software.amazon.awssdk.services.iam.model.AccessKeyMetadata;
import software.amazon.awssdk.services.iam.model.AttachedPolicy;
import software.amazon.awssdk.services.iam.model.ListAccessKeysRequest;
import software.amazon.awssdk.services.iam.model.ListAccessKeysResponse;
import software.amazon.awssdk.services.iam.model.ListAttachedUserPoliciesRequest;
import software.amazon.awssdk.services.iam.model.ListAttachedUserPoliciesResponse;
import software.amazon.awssdk.services.iam.model.ListMfaDevicesRequest;
import software.amazon.awssdk.services.iam.model.ListMfaDevicesResponse;
import software.amazon.awssdk.services.iam.model.ListUsersRequest;
import software.amazon.awssdk.services.iam.model.ListUsersResponse;
import software.amazon.awssdk.services.iam.model.MFADevice;
import software.amazon.awssdk.services.iam.model.User;

class IamUserCollectorTest {

  private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

  @Test
  void readsEveryUserAcrossPagesWithMfaKeysAndPolicies() {
    StubClients clients = new StubClients();
    clients.iam =
        new IamClient() {
          @Override
          public ListUsersResponse listUsers(ListUsersRequest request) {
            if (request.marker() == null) {
              return ListUsersResponse.builder()
                  .users(user("alice"))
                  .isTruncated(true)
                  .marker("page-2")
                  .build();
            }
            assertEquals("page-2", request.marker());
            return ListUsersResponse.builder().users(user("bob")).isTruncated(false).build();
          }

          @Override
          public ListMfaDevicesResponse listMFADevices(ListMfaDevicesRequest request) {
            return ListMfaDevicesResponse.builder()
                .mfaDevices(
                    "alice".equals(request.userName())
                        ? List.of(MFADevice.builder().serialNumber("arn:mfa").build())
                        : List.of())
                .isTruncated(false)
                .build();
          }

          @Override
          public ListAccessKeysResponse listAccessKeys(ListAccessKeysRequest request) {
            return ListAccessKeysResponse.builder()
                .accessKeyMetadata(
                    "bob".equals(request.userName())
                        ? List.of(
                            AccessKeyMetadata.builder()
                                .accessKeyId("AKIAEXAMPLE1234")
                                .status("Active")
                                .createDate(CREATED)
                                .build())
                        : List.of())
                .isTruncated(false)
                .build();
          }

          @Override
          public ListAttachedUserPoliciesResponse listAttachedUserPolicies(
              ListAttachedUserPoliciesRequest request) {
            return ListAttachedUserPoliciesResponse.builder()
                .attachedPolicies(
                    "bob".equals(request.userName())
                        ? List.of(
                            AttachedPolicy.builder()
                                .policyName("AWSCompromisedKeyQuarantineV3")
                                .build())
                        : List.of())
                .isTruncated(false)
                .build();
          }

          @Override
          public String serviceName() {
            return "iam";
          }

          @Override
          public void close() {}
        };

    List<IamUser> users = new IamUserCollector().collect(clients, "us-east-1");

    assertEquals(List.of("alice", "bob"), users.stream().map(IamUser::userName).toList());
    assertTrue(users.get(0).hasMfaDevice());
    assertFalse(users.get(1).hasMfaDevice());
    assertEquals("1234", users.get(1).accessKeys().get(0).last4());
    assertTrue(users.get(1).accessKeys().get(0).active());
    assertEquals(List.of("AWSCompromisedKeyQuarantineV3"), users.get(1).attachedPolicyNames());
  }

  private static User user(String name) {
    return User.builder()
        .userName(name)
        .arn("arn:aws:iam::111122223333:user/" + name)
        .userId("ID" + name)
        .path("/")
        .createDate(CREATED)
        .build();
  }
}
