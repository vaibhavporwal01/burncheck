package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;
import java.util.Optional;

/**
 * A CloudWatch Logs log group (logs:DescribeLogGroups).
 *
 * @param retentionDays empty when the group never expires its events
 */
public record LogGroup(
    String region,
    String arn,
    UntrustedText name,
    Optional<Integer> retentionDays,
    long storedBytes) {}
