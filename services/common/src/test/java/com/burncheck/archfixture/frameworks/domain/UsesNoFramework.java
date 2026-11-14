package com.burncheck.archfixture.frameworks.domain;

import java.time.Instant;

/** Allowed: the JDK is not a framework. */
public record UsesNoFramework(Instant at) {}
