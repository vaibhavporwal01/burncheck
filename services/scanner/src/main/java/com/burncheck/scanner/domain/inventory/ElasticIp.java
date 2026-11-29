package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.util.Optional;

/** An Elastic IP address (ec2:DescribeAddresses). */
public record ElasticIp(
    String region,
    String allocationId,
    String publicIp,
    UntrustedText name,
    Optional<String> associationId) {}
