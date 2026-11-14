package com.burncheck.archfixture.alpha.adapters;

import com.burncheck.archfixture.alpha.entry.GoodEntry;

/** Breaks the rule: adapters reaching out to entry. */
public record BadAdapter(GoodEntry entry) {}
