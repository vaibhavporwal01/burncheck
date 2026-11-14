package com.burncheck.archfixture.clean.application;

import com.burncheck.archfixture.clean.domain.CleanDomain;

/** Allowed: application depends on domain. */
public record CleanUseCase(CleanDomain domain) {}
