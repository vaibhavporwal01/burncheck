package com.burncheck.common.checks;

/** Whether the scan engine runs a registered check yet. */
public enum CheckStatus {
  /** Implemented and run on every scan. */
  ACTIVE,
  /** In SPEC and the registry (its permissions are granted), but not run yet. */
  PLANNED
}
