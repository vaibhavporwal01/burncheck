package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** An RDS DB instance (rds:DescribeDBInstances). */
public record RdsInstance(
    String region,
    String arn,
    UntrustedText name,
    String engine,
    String instanceClass,
    String status,
    boolean multiAz,
    int allocatedStorageGib,
    String storageType) {}
