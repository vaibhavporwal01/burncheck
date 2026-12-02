package com.burncheck.scanner.domain;

import com.burncheck.common.domain.FindingId;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.security.UntrustedText;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One problem a check found on one resource.
 *
 * @param resourceKey the full raw identifier (ARN, or {@code region|type|id}); the finding id is
 *     derived from it, never from {@code displayName}
 * @param region the resource's region, or {@link CoverageGap#GLOBAL}
 * @param displayName the resource's name as untrusted, truncated display text
 * @param evidence the facts behind the finding (AWS-defined values such as instance type)
 * @param monthlyCost estimated cost; empty for checks that cost nothing, or when a needed price is
 *     missing
 */
public record Finding(
    String checkId,
    Severity severity,
    String resourceKey,
    String region,
    UntrustedText displayName,
    Map<String, String> evidence,
    Optional<CentsRange> monthlyCost) {

  public Finding {
    Objects.requireNonNull(checkId);
    Objects.requireNonNull(severity);
    Objects.requireNonNull(resourceKey);
    Objects.requireNonNull(region);
    Objects.requireNonNull(displayName);
    Objects.requireNonNull(monthlyCost);
    evidence = Map.copyOf(evidence);
  }

  /** This finding with its estimated monthly cost. */
  public Finding withMonthlyCost(Optional<CentsRange> cost) {
    return new Finding(checkId, severity, resourceKey, region, displayName, evidence, cost);
  }

  /** The stable finding id for this link (UUIDv5, docs/adr/0004). */
  public UUID id(String linkId) {
    return FindingId.of(linkId, checkId, resourceKey);
  }
}
