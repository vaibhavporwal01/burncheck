package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** A node-based ElastiCache cluster (elasticache:DescribeCacheClusters). */
public record ElastiCacheCluster(
    String region,
    String arn,
    UntrustedText name,
    String engine,
    String nodeType,
    String status,
    int nodes) {}
