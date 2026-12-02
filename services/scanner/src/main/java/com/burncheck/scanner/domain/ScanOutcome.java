package com.burncheck.scanner.domain;

import com.burncheck.common.checks.CoverageNote;
import com.burncheck.common.domain.Severity;
import com.burncheck.common.money.CentsRange;
import com.burncheck.common.money.Runway;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The final state of one scan attempt.
 *
 * @param gaps reads that failed in this scan; any gap makes the scan PARTIAL
 * @param notes known limits of the checks (CoverageNote); they never change the status
 * @param burn the total estimated burn and the runway, for finished scans
 */
public record ScanOutcome(
    ScanStatus status,
    Optional<String> failureReason,
    List<Finding> findings,
    List<CoverageGap> gaps,
    List<CoverageNote> notes,
    Optional<Burn> burn,
    Instant finishedAt) {

  /** Total monthly burn of every finding, and the runway projected from it. */
  public record Burn(CentsRange monthly, Runway runway) {
    public Burn {
      Objects.requireNonNull(monthly);
      Objects.requireNonNull(runway);
    }
  }

  public ScanOutcome {
    Objects.requireNonNull(status);
    Objects.requireNonNull(failureReason);
    Objects.requireNonNull(burn);
    Objects.requireNonNull(finishedAt);
    findings = List.copyOf(findings);
    gaps = List.copyOf(gaps);
    notes = List.copyOf(notes);
    if (status == ScanStatus.QUEUED || status == ScanStatus.RUNNING) {
      throw new IllegalArgumentException("an outcome is final: " + status);
    }
  }

  public static ScanOutcome finished(
      List<Finding> findings, List<CoverageGap> gaps, List<CoverageNote> notes, Instant at) {
    return finished(findings, gaps, notes, Optional.empty(), at);
  }

  public static ScanOutcome finished(
      List<Finding> findings,
      List<CoverageGap> gaps,
      List<CoverageNote> notes,
      Optional<Burn> burn,
      Instant at) {
    return new ScanOutcome(
        gaps.isEmpty() ? ScanStatus.COMPLETED : ScanStatus.PARTIAL,
        Optional.empty(),
        findings,
        gaps,
        notes,
        burn,
        at);
  }

  public static ScanOutcome failed(ScanStatus status, String reason, Instant at) {
    return new ScanOutcome(
        status, Optional.of(reason), List.of(), List.of(), List.of(), Optional.empty(), at);
  }

  public Map<Severity, Integer> severityCounts() {
    Map<Severity, Integer> counts = new EnumMap<>(Severity.class);
    findings.forEach(f -> counts.merge(f.severity(), 1, Integer::sum));
    return counts;
  }
}
