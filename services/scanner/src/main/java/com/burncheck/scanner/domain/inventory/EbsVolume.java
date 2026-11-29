package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** An EBS volume (ec2:DescribeVolumes). */
public record EbsVolume(
    String region,
    String volumeId,
    UntrustedText name,
    String state,
    int sizeGib,
    String volumeType) {}
