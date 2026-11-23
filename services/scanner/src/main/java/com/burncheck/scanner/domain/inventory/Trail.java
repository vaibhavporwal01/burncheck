package com.burncheck.scanner.domain.inventory;

/**
 * A CloudTrail trail and whether it is recording.
 *
 * @param arn the trail ARN (identity only; never shown next to the account id in logs)
 */
public record Trail(String arn, String homeRegion, boolean multiRegion, boolean logging) {}
