package com.burncheck.scanner.domain.inventory;

import java.util.Optional;

/** The account-level S3 Block Public Access (s3:GetAccountPublicAccessBlock), empty when unset. */
public record AccountPublicAccessBlock(Optional<PublicAccessBlock> block) {}
