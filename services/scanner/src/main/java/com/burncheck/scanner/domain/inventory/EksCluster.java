package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** An EKS cluster (eks:ListClusters gives names only). */
public record EksCluster(String region, String clusterName, UntrustedText name) {}
