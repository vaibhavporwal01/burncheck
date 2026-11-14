package com.burncheck.archfixture.alpha.domain;

import com.burncheck.archfixture.alpha.adapters.GoodAdapter;

/** Breaks the rule: domain reaching into adapters. */
public record BadDomain(GoodAdapter adapter) {}
