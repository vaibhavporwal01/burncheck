package com.burncheck.scanner.domain.inventory;

/** An S3 Block Public Access configuration, at the account or bucket level. */
public record PublicAccessBlock(
    boolean blockPublicAcls,
    boolean ignorePublicAcls,
    boolean blockPublicPolicy,
    boolean restrictPublicBuckets) {}
