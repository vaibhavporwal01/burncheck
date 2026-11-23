package com.burncheck.scanner.application.port;

import com.burncheck.scanner.domain.ScanTarget;

/** Assumes the student's read-only role. Only services/scanner may call STS (CLAUDE.md rule 2). */
public interface RoleAssumer {

  /**
   * Assumes the role once, with the link's ExternalId, for 15 minutes.
   *
   * @throws AssumeRoleDeniedException when the role refuses us (stack deleted, wrong ExternalId)
   * @throws RetryableScanException on throttling or a service error
   */
  AccountReader assume(ScanTarget target);
}
