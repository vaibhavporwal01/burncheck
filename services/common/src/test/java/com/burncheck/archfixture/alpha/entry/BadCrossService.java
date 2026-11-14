package com.burncheck.archfixture.alpha.entry;

import com.burncheck.archfixture.beta.adapters.BetaAdapter;

/** Breaks the rule: one service importing another service's adapter. */
public record BadCrossService(BetaAdapter adapter) {}
