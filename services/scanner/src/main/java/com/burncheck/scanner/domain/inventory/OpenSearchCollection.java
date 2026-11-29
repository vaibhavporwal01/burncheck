package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** An OpenSearch Serverless collection (aoss:ListCollections). */
public record OpenSearchCollection(String region, String arn, UntrustedText name, String status) {}
