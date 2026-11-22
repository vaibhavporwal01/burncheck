package com.burncheck.archfixture.alpha.adapters;

import com.burncheck.archfixture.store.FakeTable;

/** Allowed: an adapter using services/store. */
public record StoreAdapter(FakeTable table) {}
