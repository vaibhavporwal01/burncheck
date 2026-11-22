package com.burncheck.archfixture.alpha.application;

import com.burncheck.archfixture.store.FakeTable;

/** Breaks the rule: application using services/store instead of a port. */
public record UseCaseUsingStore(FakeTable table) {}
