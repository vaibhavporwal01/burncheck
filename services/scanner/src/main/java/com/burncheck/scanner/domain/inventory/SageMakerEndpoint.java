package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.util.Optional;

/**
 * A SageMaker endpoint (sagemaker:ListEndpoints and DescribeEndpoint).
 *
 * @param instanceCount instances behind it across its variants, empty when serverless or unknown
 */
public record SageMakerEndpoint(
    String region,
    String arn,
    UntrustedText name,
    String status,
    Optional<Integer> instanceCount) {}
