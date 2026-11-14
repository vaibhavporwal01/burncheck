package com.burncheck.archfixture.alpha.adapters;

import com.burncheck.archfixture.alpha.domain.GoodDomain;

/** Allowed: adapters depend inward on domain. */
public record GoodAdapter(GoodDomain domain) {}
