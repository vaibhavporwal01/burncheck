package com.burncheck.scanner.application.port;

/** Proof that this delivery owns the scan. Every write after acquiring it names the attempt. */
public record Lease(String uid, String scanId, String attemptId) {}
