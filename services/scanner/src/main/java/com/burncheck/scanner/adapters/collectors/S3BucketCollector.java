package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsAccountReader;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.PublicAccessBlock;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import com.burncheck.scanner.domain.inventory.S3Bucket;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Bucket;
import software.amazon.awssdk.services.s3.model.PublicAccessBlockConfiguration;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * s3:ListAllMyBuckets, then GetBucketPolicyStatus and GetBucketPublicAccessBlock for each bucket in
 * its own region. "No policy" and "no block" are normal answers, not failures. Any other error
 * fails the collector, so a half-read list never reports a public bucket as private.
 */
public final class S3BucketCollector implements Collector<S3Bucket> {

  static final String NO_POLICY = "NoSuchBucketPolicy";
  static final String NO_BLOCK = "NoSuchPublicAccessBlockConfiguration";

  @Override
  public ResourceKind<S3Bucket> kind() {
    return Kinds.S3_BUCKETS;
  }

  @Override
  public List<S3Bucket> collect(AwsClients clients, String region) {
    List<S3Bucket> buckets = new ArrayList<>();
    for (Bucket bucket :
        clients.s3(region).listBucketsPaginator(r -> r.maxBuckets(1000)).buckets()) {
      String home =
          bucket.bucketRegion() == null ? AwsAccountReader.CONTROL_REGION : bucket.bucketRegion();
      S3Client s3 = clients.s3(home);
      String name = bucket.name();
      buckets.add(new S3Bucket(name, home, policyIsPublic(s3, name), block(s3, name)));
    }
    return buckets;
  }

  private static boolean policyIsPublic(S3Client s3, String bucket) {
    try {
      return Boolean.TRUE.equals(
          s3.getBucketPolicyStatus(r -> r.bucket(bucket)).policyStatus().isPublic());
    } catch (S3Exception e) {
      if (code(e).equals(NO_POLICY)) {
        return false;
      }
      throw e;
    }
  }

  private static Optional<PublicAccessBlock> block(S3Client s3, String bucket) {
    try {
      PublicAccessBlockConfiguration c =
          s3.getPublicAccessBlock(r -> r.bucket(bucket)).publicAccessBlockConfiguration();
      return Optional.of(
          new PublicAccessBlock(
              Boolean.TRUE.equals(c.blockPublicAcls()),
              Boolean.TRUE.equals(c.ignorePublicAcls()),
              Boolean.TRUE.equals(c.blockPublicPolicy()),
              Boolean.TRUE.equals(c.restrictPublicBuckets())));
    } catch (S3Exception e) {
      if (code(e).equals(NO_BLOCK)) {
        return Optional.empty();
      }
      throw e;
    }
  }

  private static String code(S3Exception e) {
    return e.awsErrorDetails() == null || e.awsErrorDetails().errorCode() == null
        ? ""
        : e.awsErrorDetails().errorCode();
  }
}
