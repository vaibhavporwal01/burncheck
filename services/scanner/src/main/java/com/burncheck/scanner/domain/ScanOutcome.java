package com.burncheck.scanner.domain;

import com.burncheck.common.domain.Severity;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** The final state of one scan attempt. */
public record ScanOutcome(
    ScanStatus status,
    Optional<String> failureReason,
    List<Finding> findings,
    List<CoverageGap> gaps,
    Instant finishedAt) {

  public ScanOutcome {
    Objects.requireNonNull(status);
    Objects.requireNonNull(failureReason);
    Objects.requireNonNull(finishedAt);
    findings = List.copyOf(findings);
    gaps = List.copyOf(gaps);
    if (status == ScanStatus.QUEUED || status == ScanStatus.RUNNING) {
      throw new IllegalArgumentException("an outcome is final: " + status);
    }
  }

  public static ScanOutcome finished(List<Finding> findings, List<CoverageGap> gaps, Instant at) {
    return new ScanOutcome(
        gaps.isEmpty() ? ScanStatus.COMPLETED : ScanStatus.PARTIAL,
        Optional.empty(),
        findings,
        gaps,
        at);
  }

  public static ScanOutcome failed(ScanStatus status, String reason, Instant at) {
    return new ScanOutcome(status, Optional.of(reason), List.of(), List.of(), at);
  }

  public Map<Severity, Integer> severityCounts() {
    Map<Severity, Integer> counts = new EnumMap<>(Severity.class);
    findings.forEach(f -> counts.merge(f.severity(), 1, Integer::sum));
    return counts;
  }
}
