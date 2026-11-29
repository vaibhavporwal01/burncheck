package com.burncheck.scanner.adapters.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.scanner.adapters.aws.StubClients;
import com.burncheck.scanner.domain.inventory.AccountPublicAccessBlock;
import com.burncheck.scanner.domain.inventory.PublicAccessBlock;
import com.burncheck.scanner.domain.inventory.S3Bucket;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Bucket;
import software.amazon.awssdk.services.s3.model.GetBucketPolicyStatusRequest;
import software.amazon.awssdk.services.s3.model.GetBucketPolicyStatusResponse;
import software.amazon.awssdk.services.s3.model.GetPublicAccessBlockRequest;
import software.amazon.awssdk.services.s3.model.GetPublicAccessBlockResponse;
import software.amazon.awssdk.services.s3.model.ListBucketsRequest;
import software.amazon.awssdk.services.s3.model.ListBucketsResponse;
import software.amazon.awssdk.services.s3.model.PolicyStatus;
import software.amazon.awssdk.services.s3.model.PublicAccessBlockConfiguration;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3control.S3ControlClient;
import software.amazon.awssdk.services.s3control.model.S3ControlException;

class S3CollectorsTest {

  @Test
  void readsEachBucketInItsOwnRegionAndTreatsMissingPolicyAndBlockAsAbsent() {
    StubClients clients = new StubClients();
    clients.s3.put(
        "us-east-1", lister(List.of(bucket("pub", "ap-south-1"), bucket("plain", null))));
    clients.s3.put("ap-south-1", details(Map.of("pub", true), Map.of(), Map.of()));
    // "plain" has no region in the listing, so it is read in us-east-1: no policy, no block.
    S3Client usEast = clients.s3.get("us-east-1");
    clients.s3.put("us-east-1", combined(usEast, details(Map.of(), Map.of(), Map.of())));

    List<S3Bucket> buckets = new S3BucketCollector().collect(clients, "us-east-1");

    assertEquals(
        List.of(
            new S3Bucket(
                "pub",
                "ap-south-1",
                true,
                Optional.of(new PublicAccessBlock(false, false, false, false))),
            new S3Bucket("plain", "us-east-1", false, Optional.empty())),
        buckets);
  }

  @Test
  void anyOtherErrorFailsTheCollector() {
    StubClients clients = new StubClients();
    S3Client lister = lister(List.of(bucket("b", "ap-south-1")));
    clients.s3.put("us-east-1", lister);
    clients.s3.put("ap-south-1", details(Map.of(), Map.of("b", "AccessDenied"), Map.of()));

    assertThrows(S3Exception.class, () -> new S3BucketCollector().collect(clients, "us-east-1"));
  }

  @Test
  void accountBlockIsReadOrAbsent() {
    StubClients clients = new StubClients();
    clients.s3Control = accountBlock(true);
    assertEquals(
        List.of(
            new AccountPublicAccessBlock(
                Optional.of(new PublicAccessBlock(true, true, true, true)))),
        new AccountPublicAccessBlockCollector().collect(clients, "us-east-1"));

    clients.s3Control = accountBlock(false);
    assertEquals(
        List.of(new AccountPublicAccessBlock(Optional.empty())),
        new AccountPublicAccessBlockCollector().collect(clients, "us-east-1"));
  }

  private static Bucket bucket(String name, String region) {
    return Bucket.builder().name(name).bucketRegion(region).build();
  }

  private static S3Client lister(List<Bucket> buckets) {
    return new S3Client() {
      @Override
      public ListBucketsResponse listBuckets(ListBucketsRequest request) {
        return ListBucketsResponse.builder().buckets(buckets).build();
      }

      @Override
      public String serviceName() {
        return "s3";
      }

      @Override
      public void close() {}
    };
  }

  /**
   * Bucket details: {@code publicPolicy} names buckets with a public policy (others have none);
   * {@code policyErrors} makes the policy call fail with that code; buckets in {@code blocks} get a
   * block, the rest have none except "pub", which gets an all-false block.
   */
  private static S3Client details(
      Map<String, Boolean> publicPolicy,
      Map<String, String> policyErrors,
      Map<String, Boolean> blocks) {
    return new S3Client() {
      @Override
      public GetBucketPolicyStatusResponse getBucketPolicyStatus(
          GetBucketPolicyStatusRequest request) {
        if (policyErrors.containsKey(request.bucket())) {
          throw s3Error(policyErrors.get(request.bucket()));
        }
        Boolean pub = publicPolicy.get(request.bucket());
        if (pub == null) {
          throw s3Error(S3BucketCollector.NO_POLICY);
        }
        return GetBucketPolicyStatusResponse.builder()
            .policyStatus(PolicyStatus.builder().isPublic(pub).build())
            .build();
      }

      @Override
      public GetPublicAccessBlockResponse getPublicAccessBlock(
          GetPublicAccessBlockRequest request) {
        if (!"pub".equals(request.bucket())) {
          throw s3Error(S3BucketCollector.NO_BLOCK);
        }
        return GetPublicAccessBlockResponse.builder()
            .publicAccessBlockConfiguration(
                PublicAccessBlockConfiguration.builder()
                    .blockPublicAcls(false)
                    .ignorePublicAcls(false)
                    .blockPublicPolicy(false)
                    .restrictPublicBuckets(false)
                    .build())
            .build();
      }

      @Override
      public String serviceName() {
        return "s3";
      }

      @Override
      public void close() {}
    };
  }

  private static S3Client combined(S3Client lister, S3Client details) {
    return new S3Client() {
      @Override
      public ListBucketsResponse listBuckets(ListBucketsRequest request) {
        return lister.listBuckets(request);
      }

      @Override
      public GetBucketPolicyStatusResponse getBucketPolicyStatus(
          GetBucketPolicyStatusRequest request) {
        return details.getBucketPolicyStatus(request);
      }

      @Override
      public GetPublicAccessBlockResponse getPublicAccessBlock(
          GetPublicAccessBlockRequest request) {
        return details.getPublicAccessBlock(request);
      }

      @Override
      public String serviceName() {
        return "s3";
      }

      @Override
      public void close() {}
    };
  }

  private static S3Exception s3Error(String code) {
    return (S3Exception)
        S3Exception.builder()
            .statusCode(code.startsWith("NoSuch") ? 404 : 403)
            .awsErrorDetails(AwsErrorDetails.builder().errorCode(code).build())
            .build();
  }

  private static S3ControlClient accountBlock(boolean set) {
    return new S3ControlClient() {
      @Override
      public software.amazon.awssdk.services.s3control.model.GetPublicAccessBlockResponse
          getPublicAccessBlock(
              software.amazon.awssdk.services.s3control.model.GetPublicAccessBlockRequest request) {
        assertEquals(StubClients.ACCOUNT, request.accountId());
        if (!set) {
          throw (S3ControlException)
              S3ControlException.builder()
                  .statusCode(404)
                  .awsErrorDetails(
                      AwsErrorDetails.builder().errorCode(S3BucketCollector.NO_BLOCK).build())
                  .build();
        }
        return software.amazon.awssdk.services.s3control.model.GetPublicAccessBlockResponse
            .builder()
            .publicAccessBlockConfiguration(
                software.amazon.awssdk.services.s3control.model.PublicAccessBlockConfiguration
                    .builder()
                    .blockPublicAcls(true)
                    .ignorePublicAcls(true)
                    .blockPublicPolicy(true)
                    .restrictPublicBuckets(true)
                    .build())
            .build();
      }

      @Override
      public String serviceName() {
        return "s3control";
      }

      @Override
      public void close() {}
    };
  }
}
