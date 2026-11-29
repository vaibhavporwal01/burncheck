package com.burncheck.scanner.domain.inventory;

import java.util.Optional;

/**
 * An S3 bucket, from s3:ListAllMyBuckets, GetBucketPolicyStatus and GetBucketPublicAccessBlock.
 *
 * @param policyIsPublic AWS evaluates the bucket policy as public; false when there is no policy
 * @param publicAccessBlock the bucket-level block, empty when none is set
 */
public record S3Bucket(
    String name,
    String region,
    boolean policyIsPublic,
    Optional<PublicAccessBlock> publicAccessBlock) {}
