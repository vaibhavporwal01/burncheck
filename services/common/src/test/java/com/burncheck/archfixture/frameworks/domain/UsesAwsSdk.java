package com.burncheck.archfixture.frameworks.domain;

import software.amazon.awssdk.regions.Region;

/** Breaks the rule: an AWS SDK type in the domain layer. */
public record UsesAwsSdk(Region region) {}
