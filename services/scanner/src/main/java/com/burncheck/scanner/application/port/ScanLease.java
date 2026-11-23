package com.burncheck.scanner.application.port;

import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import java.time.Instant;
import java.util.Optional;

/**
 * Ownership of a scan by one queue delivery. SQS delivers at least once, so two workers can hold
 * the same message; the lease makes sure only one scans and only the current owner writes.
 */
public interface ScanLease {

  /**
   * Takes the scan for {@code attemptId} until {@code leaseUntil}. Succeeds only when the scan
   * exists for this link and is QUEUED, or is RUNNING with an expired lease (a worker crashed).
   *
   * @return the lease, or empty when another attempt holds a live lease or the scan is finished
   */
  Optional<Lease> acquire(ScanRequest request, String attemptId, Instant now, Instant leaseUntil);

  /**
   * Gives the scan back (QUEUED, lease expired) so a retry can take it at once.
   *
   * @return false when this attempt no longer owns the scan
   */
  boolean release(Lease lease);

  /**
   * Writes the final outcome.
   *
   * @return false when this attempt no longer owns the scan; nothing is written then
   */
  boolean finish(Lease lease, ScanOutcome outcome);
}
