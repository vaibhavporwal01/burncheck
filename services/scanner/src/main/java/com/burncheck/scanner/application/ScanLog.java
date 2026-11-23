package com.burncheck.scanner.application;

/**
 * Where the use case writes its progress. Lines carry the scan id and counts only: never an
 * ExternalId, a role ARN, an account id or a resource name (CLAUDE.md security rule 4).
 */
@FunctionalInterface
public interface ScanLog {

  void info(String scanId, String message);
}
