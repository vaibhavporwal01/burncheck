package com.burncheck.scanner.domain.inventory;

/** From iam:GetAccountSummary. */
public record AccountSummary(boolean rootMfaEnabled, boolean rootAccessKeysPresent) {}
