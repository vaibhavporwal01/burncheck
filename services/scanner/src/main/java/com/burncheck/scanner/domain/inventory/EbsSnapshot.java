package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.time.Instant;
import java.util.Optional;

/** An EBS snapshot owned by the account (ec2:DescribeSnapshots). */
public record EbsSnapshot(
    String region, String snapshotId, UntrustedText name, Optional<Instant> started, int sizeGib) {}
