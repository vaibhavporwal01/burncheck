package com.burncheck.scanner.domain;

/** Lifecycle of a scan item. QUEUED and RUNNING are set by the lease; the rest are final. */
public enum ScanStatus {
  QUEUED,
  RUNNING,
  /** Every region and service was read. */
  COMPLETED,
  /** Finished with coverage gaps. */
  PARTIAL,
  /** Not run because the soft kill switch is on. */
  BLOCKED,
  /** Could not run: the link is missing or invalid, or the role refused us. */
  FAILED
}
