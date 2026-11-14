package com.burncheck.archfixture.alpha.application;

import com.burncheck.archfixture.alpha.adapters.GoodAdapter;

/** Breaks the rule: application reaching into adapters. */
public record BadUseCase(GoodAdapter adapter) {}
